package com.learningpal.service;

import com.learningpal.dto.AssessmentLeaderboardDto;
import com.learningpal.dto.LeaderboardEntryDto;
import com.learningpal.entity.*;
import com.learningpal.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Shared service for class-scoped assessment result release gating (UTC) and
 * first-attempt class leaderboard computation using batched constant-count queries.
 */
@Service
public class AssessmentReleaseAndLeaderboardService {

    public static final String MODE_IMMEDIATE = "IMMEDIATE";
    public static final String MODE_SCHEDULED = "SCHEDULED";
    public static final String MODE_MANUAL_HOLD = "MANUAL_HOLD";

    // Guardrail cap so an unexpectedly huge class never triggers unbounded ranking work.
    public static final int MAX_LEADERBOARD_STUDENTS = 500;
    public static final int TOP_ENTRIES_LIMIT = 10;

    private final ClassAssessmentSettingRepository classAssessmentSettingRepository;
    private final AttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final EnrollmentRepository enrollmentRepository;
    private Clock clock = Clock.systemUTC();

    public AssessmentReleaseAndLeaderboardService(
            ClassAssessmentSettingRepository classAssessmentSettingRepository,
            AttemptRepository attemptRepository,
            AnswerRepository answerRepository,
            EnrollmentRepository enrollmentRepository) {
        this.classAssessmentSettingRepository = classAssessmentSettingRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    /**
     * Current UTC instant for all release-window comparisons.
     */
    public Instant nowUtc() {
        return Instant.now(clock);
    }

    /**
     * Allows deterministic UTC clock control in tests without sleeping.
     */
    public void setClock(Clock clock) {
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    /**
     * Counts ungraded essay answers across all submitted attempts for an assessment within a class
     * in a single aggregate SQL query (no N+1).
     */
    @Transactional(readOnly = true)
    public int countUngradedEssaysInClass(Long classId, Long assessmentId) {
        if (classId == null || assessmentId == null) {
            return 0;
        }
        return (int) answerRepository.countUngradedEssaysByClassIdAndAssessmentId(classId, assessmentId);
    }

    /**
     * Evaluates whether results are currently released for a class assessment in UTC.
     * Enforces the hard ungraded-essay guard for delayed/held release modes.
     */
    @Transactional(readOnly = true)
    public boolean isResultsReleased(ClassAssessmentSetting setting, Long classId, Long assessmentId, Instant now) {
        if (setting == null) {
            return true;
        }
        String mode = setting.getResultReleaseMode();
        if (MODE_IMMEDIATE.equalsIgnoreCase(mode)) {
            return true;
        }
        // Hard guard: never release results while ungraded essays remain in this class
        if (countUngradedEssaysInClass(classId, assessmentId) > 0) {
            return false;
        }
        if (MODE_MANUAL_HOLD.equalsIgnoreCase(mode)) {
            return setting.isResultsReleased();
        }
        if (MODE_SCHEDULED.equalsIgnoreCase(mode)) {
            Instant effectiveNow = now != null ? now : nowUtc();
            return setting.isResultsReleased()
                    || (setting.getResultsReleaseAt() != null && !effectiveNow.isBefore(setting.getResultsReleaseAt()));
        }
        return true;
    }

    /**
     * Convenience overload looking up the setting by classId and assessmentId using UTC clock.
     */
    @Transactional(readOnly = true)
    public boolean isResultsReleased(Long classId, Long assessmentId) {
        if (classId == null || assessmentId == null) {
            return true;
        }
        ClassAssessmentSetting setting = classAssessmentSettingRepository
                .findByClassEntityIdAndAssessmentId(classId, assessmentId)
                .orElse(null);
        return isResultsReleased(setting, classId, assessmentId, nowUtc());
    }

    /**
     * Computes the class-scoped assessment leaderboard ranked by each student's
     * first submitted attempt (highest score %, fastest completion time, earliest submission).
     * Uses constant-count batched queries (no N+1) and excludes attempts with ungraded essays.
     * Never exposes internal user IDs, emails, or institution data.
     */
    @Transactional(readOnly = true)
    public AssessmentLeaderboardDto buildClassLeaderboard(
            ClassEntity cls,
            Assessment assessment,
            Long currentStudentId,
            boolean requireReleasedAndEnabled) {

        ClassAssessmentSetting setting = classAssessmentSettingRepository
                .findByClassEntityAndAssessment(cls, assessment)
                .orElse(null);
        boolean showLeaderboard = setting != null && setting.isShowLeaderboard();
        boolean resultsReleased = isResultsReleased(setting, cls.getId(), assessment.getId(), nowUtc());

        if (requireReleasedAndEnabled && (!showLeaderboard || !resultsReleased)) {
            return new AssessmentLeaderboardDto(
                    cls.getId(),
                    assessment.getId(),
                    assessment.getTitle(),
                    showLeaderboard,
                    resultsReleased,
                    0,
                    List.of(),
                    null
            );
        }

        // Query 1: Active enrolled student IDs in this class
        Set<Long> enrolledStudentIds = new HashSet<>(
                enrollmentRepository.findActiveEnrolledStudentIdsByClassId(cls.getId()));
        if (enrolledStudentIds.isEmpty()) {
            return new AssessmentLeaderboardDto(
                    cls.getId(), assessment.getId(), assessment.getTitle(),
                    showLeaderboard, resultsReleased, 0, List.of(), null
            );
        }

        // Query 2: All submitted attempts for this (classId, assessmentId) with student JOIN FETCHed,
        // already ordered by attemptNumber ASC, submittedAt ASC, id ASC so first encountered per student is their first attempt.
        List<Attempt> submittedAttempts = attemptRepository
                .findSubmittedByClassIdAndAssessmentIdWithStudent(cls.getId(), assessment.getId());

        Map<Long, Attempt> firstAttemptByStudent = new LinkedHashMap<>();
        for (Attempt att : submittedAttempts) {
            if (att.getStudent() == null) {
                continue;
            }
            Long sid = att.getStudent().getId();
            if (!enrolledStudentIds.contains(sid)) {
                continue;
            }
            if (firstAttemptByStudent.size() >= MAX_LEADERBOARD_STUDENTS
                    && !firstAttemptByStudent.containsKey(sid)
                    && !sid.equals(currentStudentId)) {
                continue;
            }
            firstAttemptByStudent.putIfAbsent(sid, att);
        }

        if (firstAttemptByStudent.isEmpty()) {
            return new AssessmentLeaderboardDto(
                    cls.getId(), assessment.getId(), assessment.getTitle(),
                    showLeaderboard, resultsReleased, 0, List.of(), null
            );
        }

        // Query 3: Single batch check for which first attempts still have ungraded essays
        List<Long> firstAttemptIds = firstAttemptByStudent.values().stream()
                .map(Attempt::getId)
                .toList();
        Set<Long> ungradedAttemptIds = new HashSet<>(
                answerRepository.findAttemptIdsWithUngradedEssays(firstAttemptIds));

        List<RankedCandidate> candidates = new ArrayList<>(firstAttemptByStudent.size());
        for (Attempt firstAttempt : firstAttemptByStudent.values()) {
            if (ungradedAttemptIds.contains(firstAttempt.getId())) {
                continue;
            }

            double score = firstAttempt.getTotalScore() != null ? firstAttempt.getTotalScore() : 0.0;
            double maxScore = firstAttempt.getMaxScore() != null ? firstAttempt.getMaxScore() : 0.0;
            double ratio = maxScore > 0.0 ? (score / maxScore) : 0.0;
            double percentage = Math.round(ratio * 1000.0) / 10.0;

            long durationSeconds = Long.MAX_VALUE;
            if (firstAttempt.getStartedAt() != null && firstAttempt.getSubmittedAt() != null
                    && !firstAttempt.getSubmittedAt().isBefore(firstAttempt.getStartedAt())) {
                durationSeconds = Duration.between(firstAttempt.getStartedAt(), firstAttempt.getSubmittedAt()).getSeconds();
            }

            candidates.add(new RankedCandidate(
                    firstAttempt.getStudent(),
                    score,
                    maxScore,
                    ratio,
                    percentage,
                    durationSeconds,
                    firstAttempt.getSubmittedAt() != null ? firstAttempt.getSubmittedAt() : Instant.EPOCH
            ));
        }

        // Deterministic sort: highest score ratio -> fastest completion -> earliest submission -> internal id tie-breaker
        candidates.sort(Comparator
                .comparingDouble(RankedCandidate::ratio).reversed()
                .thenComparingLong(RankedCandidate::durationSeconds)
                .thenComparing(RankedCandidate::submittedAt)
                .thenComparing(c -> c.student().getId()));

        List<LeaderboardEntryDto> topEntries = new ArrayList<>(Math.min(TOP_ENTRIES_LIMIT, candidates.size()));
        LeaderboardEntryDto currentUserEntry = null;
        boolean teacherView = !requireReleasedAndEnabled;

        // Deterministic short-name disambiguation in rank order (already tie-broken by stable student.id)
        Map<String, Integer> displayNameCounts = new HashMap<>();

        for (int i = 0; i < candidates.size(); i++) {
            RankedCandidate c = candidates.get(i);
            User student = c.student();
            int rank = i + 1;
            // Server-side identity check only — never trusts client-supplied student IDs
            boolean isCurrent = currentStudentId != null && student.getId().equals(currentStudentId);

            String baseShortName = LeaderboardDisplayNameFormatter.formatShortName(student.getFullName());
            int seenCount = displayNameCounts.merge(baseShortName, 1, Integer::sum);
            String displayName = seenCount == 1 ? baseShortName : baseShortName + " (" + seenCount + ")";

            if (rank > TOP_ENTRIES_LIMIT && !isCurrent) {
                continue;
            }

            long safeDuration = c.durationSeconds() == Long.MAX_VALUE ? 0L : c.durationSeconds();
            boolean includePal = rank <= 3;

            String palName = null;
            String palStyle = null;
            String palColor = null;
            String palAccessory = null;
            if (includePal) {
                boolean palHidden = Boolean.FALSE.equals(student.getPalEnabled());
                palName = (!palHidden && student.getPalName() != null && !student.getPalName().isBlank())
                        ? student.getPalName() : "Pip";
                palStyle = (!palHidden && student.getPalStyle() != null && !student.getPalStyle().isBlank())
                        ? student.getPalStyle() : "sticky";
                palColor = (!palHidden && student.getPalColor() != null && !student.getPalColor().isBlank())
                        ? student.getPalColor() : "yellow";
                palAccessory = (!palHidden && student.getPalAccessory() != null && !student.getPalAccessory().isBlank())
                        ? student.getPalAccessory() : "none";
            }

            LeaderboardEntryDto dto;
            if (teacherView) {
                dto = new LeaderboardEntryDto.TeacherEntry(
                        rank,
                        student.getFullName(),
                        displayName,
                        palName,
                        palStyle,
                        palColor,
                        palAccessory,
                        c.score(),
                        c.maxScore(),
                        c.percentage(),
                        safeDuration,
                        c.submittedAt(),
                        false
                );
            } else if (includePal) {
                dto = new LeaderboardEntryDto.PodiumEntry(
                        rank,
                        displayName,
                        palName,
                        palStyle,
                        palColor,
                        palAccessory,
                        c.score(),
                        c.maxScore(),
                        c.percentage(),
                        safeDuration,
                        c.submittedAt(),
                        isCurrent
                );
            } else {
                dto = new LeaderboardEntryDto.RowEntry(
                        rank,
                        displayName,
                        c.score(),
                        c.maxScore(),
                        c.percentage(),
                        safeDuration,
                        c.submittedAt(),
                        isCurrent
                );
            }

            if (rank <= TOP_ENTRIES_LIMIT) {
                topEntries.add(dto);
            }
            if (isCurrent) {
                currentUserEntry = dto;
            }
        }

        return new AssessmentLeaderboardDto(
                cls.getId(),
                assessment.getId(),
                assessment.getTitle(),
                showLeaderboard,
                resultsReleased,
                candidates.size(),
                topEntries,
                currentUserEntry
        );
    }

    private record RankedCandidate(
            User student,
            double score,
            double maxScore,
            double ratio,
            double percentage,
            long durationSeconds,
            Instant submittedAt
    ) {}
}
