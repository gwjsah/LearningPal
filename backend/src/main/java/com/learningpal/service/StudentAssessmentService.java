package com.learningpal.service;

import com.learningpal.dto.*;
import com.learningpal.entity.*;
import com.learningpal.exception.BadRequestException;
import com.learningpal.exception.ResourceNotFoundException;
import com.learningpal.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Service managing student assessment workflows:
 * dashboard catalog, starting/resuming attempts, submitting responses, and reviewing auto-graded results.
 */
@Service
public class StudentAssessmentService {

    private static final long TIMER_GRACE_SECONDS = 30L;

    private final AssessmentRepository assessmentRepository;
    private final AssessmentQuestionRepository assessmentQuestionRepository;
    private final AttemptRepository attemptRepository;
    private final AnswerRepository answerRepository;
    private final ChoiceRepository choiceRepository;
    private final UserRepository userRepository;
    private final GradingService gradingService;
    private final GapAnalysisService gapAnalysisService;
    private final SubjectRepository subjectRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ClassAssessmentSettingRepository classAssessmentSettingRepository;
    private final AssessmentAccessRepository assessmentAccessRepository;
    private final QuestionAcceptedAnswerRepository acceptedAnswerRepository;
    private final AnswerRubricScoreRepository answerRubricScoreRepository;
    private final ClassEntityRepository classEntityRepository;
    private final AssessmentReleaseAndLeaderboardService releaseAndLeaderboardService;
    private final TenantAccess tenantAccess;

    public StudentAssessmentService(
            AssessmentRepository assessmentRepository,
            AssessmentQuestionRepository assessmentQuestionRepository,
            AttemptRepository attemptRepository,
            AnswerRepository answerRepository,
            ChoiceRepository choiceRepository,
            UserRepository userRepository,
            GradingService gradingService,
            GapAnalysisService gapAnalysisService,
            SubjectRepository subjectRepository,
            EnrollmentRepository enrollmentRepository,
            ClassAssessmentSettingRepository classAssessmentSettingRepository,
            AssessmentAccessRepository assessmentAccessRepository,
            QuestionAcceptedAnswerRepository acceptedAnswerRepository,
            AnswerRubricScoreRepository answerRubricScoreRepository,
            ClassEntityRepository classEntityRepository,
            AssessmentReleaseAndLeaderboardService releaseAndLeaderboardService,
            TenantAccess tenantAccess) {
        this.assessmentRepository = assessmentRepository;
        this.assessmentQuestionRepository = assessmentQuestionRepository;
        this.attemptRepository = attemptRepository;
        this.answerRepository = answerRepository;
        this.choiceRepository = choiceRepository;
        this.userRepository = userRepository;
        this.gradingService = gradingService;
        this.gapAnalysisService = gapAnalysisService;
        this.subjectRepository = subjectRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.classAssessmentSettingRepository = classAssessmentSettingRepository;
        this.assessmentAccessRepository = assessmentAccessRepository;
        this.acceptedAnswerRepository = acceptedAnswerRepository;
        this.answerRubricScoreRepository = answerRubricScoreRepository;
        this.classEntityRepository = classEntityRepository;
        this.releaseAndLeaderboardService = releaseAndLeaderboardService;
        this.tenantAccess = tenantAccess;
    }

    /**
     * Lists all published assessments for a specific subject after verifying student enrollment.
     */
    @Transactional(readOnly = true)
    public List<StudentAssessmentDto> getAvailableAssessmentsBySubject(Long subjectId, String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        Institution studentInst = student.getInstitution();
        if (subject.getOwner() != null && subject.getOwner().getInstitution() != null) {
            if (studentInst == null || !subject.getOwner().getInstitution().getId().equals(studentInst.getId())) {
                throw new ResourceNotFoundException("Resource not found");
            }
        }

        if (!enrollmentRepository.existsByStudentAndSubject(student, subject)) {
            throw new ResourceNotFoundException("Resource not found");
        }

        List<Assessment> published = assessmentRepository.findBySubjectAndStatus(subject, AssessmentStatus.PUBLISHED);
        if (studentInst != null) {
            published = published.stream()
                    .filter(a -> a.getCreatedBy() == null || a.getCreatedBy().getInstitution() == null
                            || a.getCreatedBy().getInstitution().getId().equals(studentInst.getId()))
                    .toList();
        }
        return mapToAssessmentDtos(student, published);
    }

    /**
     * Lists all published assessments with the student's latest attempt status.
     * Scoped strictly to subjects with active class enrollments in the caller's institution.
     */
    @Transactional(readOnly = true)
    public List<StudentAssessmentDto> getAvailableAssessments(String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Institution institution = student.getInstitution();
        if (institution == null) {
            return Collections.emptyList();
        }

        List<Enrollment> enrollments = enrollmentRepository.findByStudent(student);
        Set<Long> activeSubjectIds = new HashSet<>();
        for (Enrollment e : enrollments) {
            ClassEntity cls = e.getClassEntity();
            if (cls != null && cls.getStatus() == ClassStatus.ACTIVE &&
                    cls.getInstitution() != null && cls.getInstitution().getId().equals(institution.getId()) &&
                    cls.getSubject() != null) {
                activeSubjectIds.add(cls.getSubject().getId());
            }
        }

        if (activeSubjectIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<Assessment> published = assessmentRepository.findByStatus(AssessmentStatus.PUBLISHED).stream()
                .filter(a -> a.getSubject() != null && activeSubjectIds.contains(a.getSubject().getId()))
                .filter(a -> a.getCreatedBy() == null || a.getCreatedBy().getInstitution() == null
                        || a.getCreatedBy().getInstitution().getId().equals(institution.getId()))
                .toList();

        return mapToAssessmentDtos(student, published);
    }

    private List<StudentAssessmentDto> mapToAssessmentDtos(User student, List<Assessment> assessments) {
        List<StudentAssessmentDto> list = new ArrayList<>();
        Instant now = releaseAndLeaderboardService.nowUtc();

        for (Assessment a : assessments) {
            long count = assessmentQuestionRepository.countByAssessmentId(a.getId());

            // Class-scoped assessment schedule and retake enforcement
            Optional<ClassEntity> activeClassOpt = enrollmentRepository.findActiveClassByStudentAndSubject(student, a.getSubject());
            List<Attempt> allAttempts = attemptRepository.findByStudentAndAssessmentOrderByAttemptNumberDesc(student, a);
            List<Attempt> attempts = activeClassOpt.map(cls -> allAttempts.stream()
                            .filter(att -> att.getClassId() == null || att.getClassId().equals(cls.getId()))
                            .toList())
                    .orElse(allAttempts);
            Attempt latest = attempts.isEmpty() ? null : attempts.get(0);

            // Resolve classId even for archived classes so held results never leak after archiving
            Long resolvedClassId = activeClassOpt.map(ClassEntity::getId)
                    .orElseGet(() -> (latest != null && latest.getClassId() != null)
                            ? latest.getClassId()
                            : enrollmentRepository.findClassIdByStudentAndSubject(student, a.getSubject()).orElse(null));

            ClassAssessmentSetting setting = resolvedClassId != null
                    ? classAssessmentSettingRepository.findByClassEntityIdAndAssessmentId(resolvedClassId, a.getId()).orElse(null)
                    : null;
            AssessmentAccess access = activeClassOpt.flatMap(cls -> assessmentAccessRepository.findByAssessmentAndStudent(a, student)
                    .filter(acc -> isAccessValidForClass(acc, cls))).orElse(null);

            Instant availableFrom = setting != null ? setting.getAvailableFrom() : a.getAvailableFrom();
            Instant availableUntil = (access != null && access.getExtendedUntil() != null)
                    ? access.getExtendedUntil()
                    : (setting != null ? setting.getAvailableUntil() : a.getAvailableUntil());
            boolean allowRetakes = setting != null ? setting.isAllowRetakes() : true;
            boolean isClassLocked = setting != null && setting.isLocked();
            boolean retakeUnlocked = access != null && access.isReopened();

            boolean hasSubmitted = attempts.stream().anyMatch(att -> att.getStatus() == AttemptStatus.SUBMITTED);
            boolean hasInProgress = attempts.stream().anyMatch(att -> att.getStatus() == AttemptStatus.IN_PROGRESS);

            String accessStatus = "OPEN";
            String lockReason = null;
            boolean canStart = true;

            if (activeClassOpt.isEmpty()) {
                accessStatus = "CLASS_ARCHIVED";
                lockReason = "This class is archived. New attempts cannot be started.";
                canStart = false;
            } else if (isClassLocked) {
                accessStatus = "LOCKED";
                lockReason = "Locked by your teacher until class schedule.";
                canStart = false;
            } else if (availableFrom != null && now.isBefore(availableFrom)) {
                accessStatus = "NOT_OPEN_YET";
                lockReason = "This assessment is not open yet.";
                canStart = false;
            } else if (availableUntil != null && now.isAfter(availableUntil)) {
                accessStatus = "CLOSED";
                lockReason = "This assessment was closed by your teacher.";
                canStart = false;
            } else if (hasSubmitted && !hasInProgress && !allowRetakes && !retakeUnlocked) {
                accessStatus = "RETAKE_LOCKED";
                lockReason = "Retakes are locked for this assessment by your teacher.";
                canStart = false;
            }

            boolean resultsReleased = resolvedClassId == null
                    || releaseAndLeaderboardService.isResultsReleased(setting, resolvedClassId, a.getId(), now);
            boolean showLeaderboard = setting != null && setting.isShowLeaderboard();
            boolean hideScore = latest != null && latest.getStatus() == AttemptStatus.SUBMITTED && !resultsReleased;

            boolean awaitingGrading = !hideScore
                    && latest != null
                    && latest.getStatus() == AttemptStatus.SUBMITTED
                    && answerRepository.findByAttempt(latest).stream()
                            .anyMatch(ans -> ans.getQuestion().getType() == QuestionType.ESSAY && ans.getFinalScore() == null);

            list.add(new StudentAssessmentDto(
                    a.getId(),
                    a.getTitle(),
                    a.getDescription(),
                    a.getSubject().getName(),
                    (int) count,
                    latest != null ? latest.getStatus().name() : null,
                    (latest != null && !hideScore) ? latest.getTotalScore() : null,
                    (latest != null && !hideScore) ? latest.getMaxScore() : null,
                    latest != null ? latest.getId() : null,
                    latest != null ? latest.getSubmittedAt() : null,
                    accessStatus,
                    lockReason,
                    canStart,
                    awaitingGrading,
                    availableFrom,
                    availableUntil,
                    resultsReleased,
                    showLeaderboard
            ));
        }
        return list;
    }

    /**
     * Starts a new attempt or resumes an existing IN_PROGRESS attempt.
     * Guaranteed not to leak correct choices or explanations.
     */
    @Transactional
    public StartAttemptResponseDto startOrResumeAttempt(Long assessmentId, String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Assessment assessment = assessmentRepository.findById(assessmentId)
                .filter(a -> a.getStatus() == AssessmentStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        Institution studentInst = student.getInstitution();
        if (assessment.getCreatedBy() != null && assessment.getCreatedBy().getInstitution() != null) {
            if (studentInst == null || !assessment.getCreatedBy().getInstitution().getId().equals(studentInst.getId())) {
                throw new ResourceNotFoundException("Resource not found");
            }
        }
        if (assessment.getSubject() != null && assessment.getSubject().getOwner() != null && assessment.getSubject().getOwner().getInstitution() != null) {
            if (studentInst == null || !assessment.getSubject().getOwner().getInstitution().getId().equals(studentInst.getId())) {
                throw new ResourceNotFoundException("Resource not found");
            }
        }

        if (!enrollmentRepository.existsByStudentAndSubject(student, assessment.getSubject())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        Optional<ClassEntity> activeClassOpt = enrollmentRepository.findActiveClassByStudentAndSubject(student, assessment.getSubject());
        if (activeClassOpt.isEmpty()) {
            throw new BadRequestException("This class is archived. New attempts cannot be started.");
        }
        ClassEntity activeClass = activeClassOpt.get();

        // Enforce class-scoped assessment window and retake allowance
        ClassAssessmentSetting setting = classAssessmentSettingRepository.findByClassEntityAndAssessment(activeClass, assessment).orElse(null);
        AssessmentAccess access = assessmentAccessRepository.findByAssessmentAndStudent(assessment, student)
                .filter(acc -> isAccessValidForClass(acc, activeClass))
                .orElse(null);

        Instant now = Instant.now();
        Instant availableFrom = setting != null ? setting.getAvailableFrom() : assessment.getAvailableFrom();
        Instant availableUntil = (access != null && access.getExtendedUntil() != null)
                ? access.getExtendedUntil()
                : (setting != null ? setting.getAvailableUntil() : assessment.getAvailableUntil());
        boolean allowRetakes = setting != null ? setting.isAllowRetakes() : true;
        boolean isClassLocked = setting != null && setting.isLocked();
        boolean retakeUnlocked = access != null && access.isReopened();

        if (isClassLocked) {
            throw new BadRequestException("This assessment is currently locked by your teacher.");
        }
        if (availableFrom != null && now.isBefore(availableFrom)) {
            throw new BadRequestException("This assessment is not open yet (opens at " + availableFrom + ").");
        }
        if (availableUntil != null && now.isAfter(availableUntil)) {
            throw new BadRequestException("This assessment was closed by your teacher on " + availableUntil + ".");
        }

        List<Attempt> allAttempts =
                attemptRepository.findByStudentAndAssessmentOrderByAttemptNumberDesc(student, assessment);
        List<Attempt> existingAttempts = allAttempts.stream()
                .filter(att -> att.getClassId() == null || att.getClassId().equals(activeClass.getId()))
                .toList();

        Attempt attempt = null;
        for (Attempt a : existingAttempts) {
            if (a.getStatus() == AttemptStatus.IN_PROGRESS) {
                attempt = a;
                break;
            }
        }

        boolean hasSubmitted = existingAttempts.stream().anyMatch(a -> a.getStatus() == AttemptStatus.SUBMITTED);
        if (attempt == null && hasSubmitted && !allowRetakes && !retakeUnlocked) {
            throw new BadRequestException("Retakes are locked for this assessment by your teacher.");
        }

        if (attempt == null) {
            int nextAttemptNumber = allAttempts.size() + 1;
            Attempt newAttempt = new Attempt(student, assessment, nextAttemptNumber);
            newAttempt.setClassId(activeClass.getId());
            attempt = attemptRepository.save(newAttempt);

            // If this retake was unlocked specifically by teacher, consume the reopen token
            if (retakeUnlocked && !allowRetakes) {
                access.consumeReopen();
                assessmentAccessRepository.save(access);
            }
        }

        List<AssessmentQuestion> assessmentQuestions =
                assessmentQuestionRepository.findByAssessmentOrderByPositionAsc(assessment);

        List<QuestionItemDto> questions = new ArrayList<>();
        for (AssessmentQuestion aq : assessmentQuestions) {
            Question q = aq.getQuestion();
            QuestionType type = q.getType() != null ? q.getType().canonical() : QuestionType.MULTIPLE_CHOICE;

            // SECURITY: Never return accepted answers or rubric criteria in quiz-taking payloads
            List<ChoiceItemDto> choiceDtos = new ArrayList<>();
            if (type == QuestionType.MULTIPLE_CHOICE) {
                for (Choice c : choiceRepository.findByQuestion(q)) {
                    choiceDtos.add(new ChoiceItemDto(c.getId(), c.getLabel(), c.getText()));
                }
            }

            questions.add(new QuestionItemDto(
                    q.getId(),
                    q.getTopic().getName(),
                    q.getText(),
                    q.getPoints(),
                    choiceDtos,
                    type.name()
            ));
        }

        return new StartAttemptResponseDto(
                attempt.getId(),
                assessment.getId(),
                assessment.getTitle(),
                assessment.getDescription(),
                attempt.getAttemptNumber(),
                questions,
                attempt.getStartedAt(),
                assessment.getTimeLimitMinutes(),
                assessment.isStrictMode(),
                attempt.getTabSwitchCount(),
                attempt.getFullscreenExitCount(),
                attempt.getPasteAttemptCount(),
                attempt.isFlagged()
        );
    }

    /**
     * Records an integrity violation (tab switch, fullscreen exit, or paste attempt)
     * for an IN_PROGRESS attempt owned by the calling student.
     * Automatically flags the attempt when focus violations reach 3 or more.
     */
    @Transactional
    public ViolationSummaryDto recordViolation(Long attemptId, RecordViolationRequest request, String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        if (!enrollmentRepository.existsByStudentAndSubject(student, attempt.getAssessment().getSubject())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new BadRequestException("Cannot record violation on a finalized attempt.");
        }

        if (!attempt.getAssessment().isStrictMode()) {
            throw new BadRequestException("Violation tracking is only enabled for strict-mode assessments.");
        }

        Integer limitMinutes = attempt.getAssessment().getTimeLimitMinutes();
        if (limitMinutes != null && limitMinutes > 0 && attempt.getStartedAt() != null) {
            Instant hardCutoff = attempt.getStartedAt().plusSeconds(limitMinutes * 60L + TIMER_GRACE_SECONDS);
            if (Instant.now().isAfter(hardCutoff)) {
                throw new BadRequestException("Time limit exceeded for this assessment.");
            }
        }

        String normalized = request.type() != null ? request.type().trim().toUpperCase(Locale.ROOT) : "";
        switch (normalized) {
            case "TAB_SWITCH" -> attempt.setTabSwitchCount(Math.min(999, attempt.getTabSwitchCount() + 1));
            case "FULLSCREEN_EXIT" -> attempt.setFullscreenExitCount(Math.min(999, attempt.getFullscreenExitCount() + 1));
            case "PASTE_ATTEMPT" -> attempt.setPasteAttemptCount(Math.min(999, attempt.getPasteAttemptCount() + 1));
            default -> throw new BadRequestException("Unsupported violation type: " + request.type());
        }

        if (attempt.getTotalFocusViolations() >= 3) {
            attempt.setFlagged(true);
        }

        attemptRepository.save(attempt);

        return new ViolationSummaryDto(
                attempt.getId(),
                attempt.getTabSwitchCount(),
                attempt.getFullscreenExitCount(),
                attempt.getPasteAttemptCount(),
                attempt.getTotalFocusViolations(),
                attempt.isFlagged()
        );
    }

    /**
     * Submits and auto-grades an attempt.
     */
    @Transactional
    public SubmitAttemptResponse submitAttempt(Long attemptId, SubmitAttemptRequest request, String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Attempt not found: " + attemptId));

        // Ownership enforcement
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        // Enrollment enforcement
        if (!enrollmentRepository.existsByStudentAndSubject(student, attempt.getAssessment().getSubject())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        Assessment assessment = attempt.getAssessment();
        if (assessment.getStatus() != AssessmentStatus.PUBLISHED) {
            throw new BadRequestException("This assessment is no longer published.");
        }

        Instant now = Instant.now();
        if (attempt.getClassId() != null) {
            ClassEntity attemptClass = enrollmentRepository.findByStudent(student).stream()
                    .map(Enrollment::getClassEntity)
                    .filter(Objects::nonNull)
                    .filter(c -> c.getId().equals(attempt.getClassId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
            if (attemptClass.getStatus() != ClassStatus.ACTIVE) {
                throw new BadRequestException("This class is archived. Attempts can no longer be submitted.");
            }
            ClassAssessmentSetting setting = classAssessmentSettingRepository
                    .findByClassEntityAndAssessment(attemptClass, assessment)
                    .orElse(null);
            AssessmentAccess access = assessmentAccessRepository
                    .findByAssessmentAndStudent(assessment, student)
                    .filter(acc -> isAccessValidForClass(acc, attemptClass))
                    .orElse(null);
            if (setting != null && setting.isLocked()) {
                throw new BadRequestException("This assessment is currently locked by your teacher.");
            }
            Instant availableUntil = (access != null && access.getExtendedUntil() != null)
                    ? access.getExtendedUntil()
                    : (setting != null ? setting.getAvailableUntil() : assessment.getAvailableUntil());
            if (availableUntil != null && now.isAfter(availableUntil.plusSeconds(30L))) {
                throw new BadRequestException("The submission window for this assessment has closed.");
            }
        } else if (assessment.getAvailableUntil() != null && now.isAfter(assessment.getAvailableUntil().plusSeconds(30L))) {
            throw new BadRequestException("The submission window for this assessment has closed.");
        }

        // Server-side time limit with 30s network grace for 00:00 client auto-submits; reject anything past deadline + 30s
        Integer timeLimitMinutes = assessment.getTimeLimitMinutes();
        if (timeLimitMinutes != null && timeLimitMinutes > 0 && attempt.getStartedAt() != null) {
            Instant hardCutoff = attempt.getStartedAt().plusSeconds(timeLimitMinutes * 60L + 30L);
            if (now.isAfter(hardCutoff)) {
                throw new BadRequestException("Time limit exceeded for this assessment.");
            }
            attempt.setTimedOut(false);
        }

        gradingService.gradeAndSubmit(attempt, request.answers());

        boolean resultsReleased = attempt.getClassId() == null
                || releaseAndLeaderboardService.isResultsReleased(attempt.getClassId(), assessment.getId());

        // Automatically update topic mastery & diagnostic gap analysis ONLY when results are released
        if (resultsReleased) {
            if (attempt.getClassId() != null) {
                gapAnalysisService.recalculateForStudentInClass(student.getId(), attempt.getClassId());
            } else {
                gapAnalysisService.recalculateForStudent(student.getId());
            }
        }

        String msg = resultsReleased
                ? "Attempt submitted and graded successfully."
                : "Attempt submitted. Results are sealed until released by your teacher.";
        return new SubmitAttemptResponse(attempt.getId(), msg, resultsReleased);
    }

    /**
     * Retrieves comprehensive result review for a finalized attempt.
     */
    @Transactional(readOnly = true)
    public AttemptResultDto getAttemptResult(Long attemptId, String studentEmail) {
        User student = getStudentByEmail(studentEmail);
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // Ownership enforcement
        if (!attempt.getStudent().getId().equals(student.getId())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        // Enrollment enforcement
        if (!enrollmentRepository.existsByStudentAndSubject(student, attempt.getAssessment().getSubject())) {
            throw new ResourceNotFoundException("Resource not found");
        }

        if (attempt.getStatus() != AttemptStatus.SUBMITTED) {
            throw new BadRequestException("Assessment attempt is still in progress.");
        }

        ClassAssessmentSetting setting = attempt.getClassId() != null
                ? classAssessmentSettingRepository
                        .findByClassEntityIdAndAssessmentId(attempt.getClassId(), attempt.getAssessment().getId())
                        .orElse(null)
                : null;
        boolean resultsReleased = attempt.getClassId() == null
                || releaseAndLeaderboardService.isResultsReleased(
                        setting, attempt.getClassId(), attempt.getAssessment().getId(), releaseAndLeaderboardService.nowUtc());
        boolean showLeaderboard = setting != null && setting.isShowLeaderboard();

        if (!resultsReleased) {
            return new AttemptResultDto(
                    attempt.getId(),
                    attempt.getAssessment().getId(),
                    attempt.getAssessment().getTitle(),
                    null,
                    null,
                    null,
                    attempt.getSubmittedAt(),
                    List.of(),
                    List.of(),
                    false,
                    0,
                    false,
                    showLeaderboard
            );
        }

        List<Answer> answers = answerRepository.findByAttempt(attempt);

        // Topic breakdown aggregation: topicName -> [correctCount, totalCount]
        Map<String, int[]> topicCounts = new LinkedHashMap<>();
        List<QuestionReviewDto> questionReviews = new ArrayList<>();
        int ungradedEssayCount = 0;

        for (Answer ans : answers) {
            Question q = ans.getQuestion();
            QuestionType type = q.getType() != null ? q.getType().canonical() : QuestionType.MULTIPLE_CHOICE;
            String topicName = q.getTopic().getName();
            topicCounts.putIfAbsent(topicName, new int[]{0, 0});

            int[] counts = topicCounts.get(topicName);
            counts[1]++; // total in topic

            List<ChoiceReviewDto> choiceReviews = new ArrayList<>();
            Long correctChoiceId = null;
            Long studentChoiceId = null;
            List<String> acceptedAnswers = List.of();
            List<StudentRubricScoreDto> rubricScores = List.of();
            boolean graded = true;

            if (type == QuestionType.MULTIPLE_CHOICE) {
                for (Choice c : choiceRepository.findByQuestion(q)) {
                    if (c.isCorrect()) {
                        correctChoiceId = c.getId();
                    }
                    choiceReviews.add(new ChoiceReviewDto(c.getId(), c.getLabel(), c.getText()));
                }
                studentChoiceId = ans.getSelectedChoice() != null ? ans.getSelectedChoice().getId() : null;
            } else if (type == QuestionType.ENUMERATION) {
                acceptedAnswers = acceptedAnswerRepository.findByQuestionOrderByDisplayOrderAsc(q).stream()
                        .map(QuestionAcceptedAnswer::getAnswerText)
                        .toList();
            } else if (type == QuestionType.ESSAY) {
                graded = ans.getFinalScore() != null;
                if (!graded) {
                    ungradedEssayCount++;
                } else {
                    // Show rubric criteria and per-criterion points to student ONLY after grading
                    rubricScores = answerRubricScoreRepository.findByAnswer(ans).stream()
                            .sorted(Comparator.comparingInt(s -> s.getCriterion().getDisplayOrder()))
                            .map(s -> new StudentRubricScoreDto(
                                    s.getCriterion().getId(),
                                    s.getCriterion().getName(),
                                    s.getCriterion().getDescription(),
                                    s.getCriterion().getMaxPoints(),
                                    s.getPointsAwarded()
                            ))
                            .toList();
                }
            }

            boolean isCorrect;
            if (!graded) {
                isCorrect = false;
            } else if (ans.getFinalScore() != null && q.getPoints() != null) {
                isCorrect = ans.getFinalScore() >= q.getPoints();
            } else {
                isCorrect = correctChoiceId != null && correctChoiceId.equals(studentChoiceId);
            }

            if (isCorrect) {
                counts[0]++; // correct in topic
            }

            boolean adjusted = ans.getTeacherScore() != null;

            questionReviews.add(new QuestionReviewDto(
                    q.getId(),
                    q.getText(),
                    topicName,
                    choiceReviews,
                    studentChoiceId,
                    correctChoiceId,
                    // Hide ESSAY model-answer note (explanation) until the teacher grades the answer
                    (type == QuestionType.ESSAY && !graded) ? null : q.getExplanation(),
                    ans.getFinalScore(),
                    q.getPoints(),
                    isCorrect,
                    adjusted,
                    ans.getTeacherComment(),
                    ans.getAutoScore(),
                    ans.getTeacherScore(),
                    type.name(),
                    ans.getTextAnswer(),
                    acceptedAnswers,
                    rubricScores,
                    graded
            ));
        }

        List<TopicBreakdownDto> topicBreakdowns = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : topicCounts.entrySet()) {
            topicBreakdowns.add(new TopicBreakdownDto(entry.getKey(), entry.getValue()[0], entry.getValue()[1]));
        }

        double score = attempt.getTotalScore() != null ? attempt.getTotalScore() : 0.0;
        double maxScore = attempt.getMaxScore() != null ? attempt.getMaxScore() : 0.0;
        double percentage = maxScore > 0 ? (score / maxScore) * 100.0 : 0.0;

        return new AttemptResultDto(
                attempt.getId(),
                attempt.getAssessment().getId(),
                attempt.getAssessment().getTitle(),
                score,
                maxScore,
                Math.round(percentage * 10.0) / 10.0,
                attempt.getSubmittedAt(),
                topicBreakdowns,
                questionReviews,
                ungradedEssayCount > 0,
                ungradedEssayCount,
                true,
                showLeaderboard
        );
    }

    /**
     * Retrieves the class-scoped assessment leaderboard for an enrolled active student.
     * Enforces zero-leakage 404 for wrong role, cross-institution, unenrolled student,
     * unknown assessment, or when the teacher toggle showLeaderboard is OFF.
     */
    @Transactional
    public AssessmentLeaderboardDto getClassAssessmentLeaderboard(Long classId, Long assessmentId, String studentEmail) {
        User student = userRepository.findByEmail(studentEmail.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
        if (student.getRole() != Role.STUDENT || student.getStatus() != UserStatus.ACTIVE) {
            throw new ResourceNotFoundException("Resource not found");
        }

        ClassEntity cls = classEntityRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        tenantAccess.requireSameInstitution(student, cls.getInstitution());

        if (!enrollmentRepository.existsByStudentAndClassEntity(student, cls)) {
            throw new ResourceNotFoundException("Resource not found");
        }

        Assessment assessment = assessmentRepository.findById(assessmentId)
                .filter(a -> a.getStatus() == AssessmentStatus.PUBLISHED)
                .filter(a -> cls.getSubject() != null && a.getSubject() != null
                        && a.getSubject().getId().equals(cls.getSubject().getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));

        // When teacher toggle is OFF, leaderboard does not exist for students (404)
        ClassAssessmentSetting setting = classAssessmentSettingRepository
                .findByClassEntityAndAssessment(cls, assessment)
                .orElse(null);
        if (setting == null || !setting.isShowLeaderboard()) {
            throw new ResourceNotFoundException("Resource not found");
        }

        gapAnalysisService.materializeDueScheduledReleasesForClass(cls.getId());

        return releaseAndLeaderboardService.buildClassLeaderboard(cls, assessment, student.getId(), true);
    }

    private boolean isAccessValidForClass(AssessmentAccess access, ClassEntity cls) {
        if (access == null || cls == null) {
            return false;
        }
        return access.getReopenedBy() == null || cls.getTeacher() == null
                || access.getReopenedBy().getId().equals(cls.getTeacher().getId());
    }

    private User getStudentByEmail(String email) {
        return userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Student user not found with email: " + email));
    }
}

