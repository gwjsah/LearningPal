package com.learningpal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningpal.config.JwtService;
import com.learningpal.dto.UpdateClassAssessmentSettingRequest;
import com.learningpal.entity.*;
import com.learningpal.repository.*;
import com.learningpal.service.AssessmentReleaseAndLeaderboardService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@DisplayName("Assessment Delayed Result Release & Class Leaderboard Integration Tests")
public class AssessmentLeaderboardAndReleaseTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private InstitutionRepository institutionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private TopicRepository topicRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ChoiceRepository choiceRepository;
    @Autowired private EssayRubricCriterionRepository rubricCriterionRepository;
    @Autowired private AssessmentRepository assessmentRepository;
    @Autowired private AssessmentQuestionRepository assessmentQuestionRepository;
    @Autowired private ClassEntityRepository classEntityRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private ClassAssessmentSettingRepository classAssessmentSettingRepository;
    @Autowired private AttemptRepository attemptRepository;
    @Autowired private AnswerRepository answerRepository;
    @Autowired private AnswerRubricScoreRepository answerRubricScoreRepository;
    @Autowired private StudentTopicMasteryRepository studentTopicMasteryRepository;
    @Autowired private AssessmentReleaseAndLeaderboardService releaseAndLeaderboardService;
    @Autowired private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void resetClock() {
        releaseAndLeaderboardService.setClock(Clock.systemUTC());
    }

    private Institution inst;
    private User teacher;
    private User otherTeacher;
    private User student1;
    private User outsiderStudent;
    private Subject subject;
    private Topic topic;
    private ClassEntity classroom;

    private String teacherToken;
    private String otherTeacherToken;
    private String student1Token;
    private String outsiderToken;

    @BeforeEach
    void setUp() {
        answerRubricScoreRepository.deleteAll();
        answerRepository.deleteAll();
        attemptRepository.deleteAll();
        studentTopicMasteryRepository.deleteAll();
        classAssessmentSettingRepository.deleteAll();
        enrollmentRepository.deleteAll();
        classEntityRepository.deleteAll();

        inst = institutionRepository.findByCode("TEST_INST_LB")
                .orElseGet(() -> institutionRepository.save(
                        new Institution("Leaderboard Test Inst", "TEST_INST_LB", InstitutionStatus.ACTIVE)));

        teacher = getOrCreateUser("lb.teacher@test.edu", "LB Teacher", Role.TEACHER, inst);
        otherTeacher = getOrCreateUser("lb.other@test.edu", "Other Teacher", Role.TEACHER, inst);
        student1 = getOrCreateUser("lb.student1@test.edu", "Alice First", Role.STUDENT, inst);
        student1.setPalName("Mochi");
        student1.setPalStyle("cat");
        student1.setPalColor("mint");
        userRepository.save(student1);

        outsiderStudent = getOrCreateUser("lb.outsider@test.edu", "Outsider Sam", Role.STUDENT, inst);

        teacherToken = jwtService.generateToken(teacher);
        otherTeacherToken = jwtService.generateToken(otherTeacher);
        student1Token = jwtService.generateToken(student1);
        outsiderToken = jwtService.generateToken(outsiderStudent);

        subject = subjectRepository.findByCode("LB_TEST_SUBJ")
                .orElseGet(() -> {
                    Subject s = new Subject("LB_TEST_SUBJ", "Leaderboard Subject", "Test subject");
                    s.setOwner(teacher);
                    return subjectRepository.save(s);
                });

        topic = topicRepository.findBySubjectOrderByDisplayOrderAsc(subject).stream()
                .findFirst()
                .orElseGet(() -> topicRepository.save(new Topic(subject, "Core Concepts", "Core topic", 1)));

        classroom = new ClassEntity();
        classroom.setName("Section A");
        classroom.setJoinCode("LB" + (System.nanoTime() % 10000));
        classroom.setSubject(subject);
        classroom.setTeacher(teacher);
        classroom.setInstitution(inst);
        classroom.setStatus(ClassStatus.ACTIVE);
        classroom.setEnrollmentOpen(true);
        classroom = classEntityRepository.save(classroom);

        enrollmentRepository.save(new Enrollment(student1, classroom));
    }

    private User getOrCreateUser(String email, String fullName, Role role, Institution institution) {
        return userRepository.findByEmail(email).orElseGet(() ->
                userRepository.save(new User(fullName, email, passwordEncoder.encode("Pass123!"), role, UserStatus.ACTIVE, institution)));
    }

    private Assessment createMcqAssessment(String title, List<Question> outQuestions, List<Choice> outCorrectChoices) {
        Assessment asm = new Assessment();
        asm.setTitle(title);
        asm.setDescription("Test assessment");
        asm.setSubject(subject);
        asm.setCreatedBy(teacher);
        asm.setStatus(AssessmentStatus.PUBLISHED);
        asm = assessmentRepository.save(asm);

        for (int i = 1; i <= 3; i++) {
            Question q = new Question();
            q.setTopic(topic);
            q.setType(QuestionType.MULTIPLE_CHOICE);
            q.setText("Question " + i + " for " + title);
            q.setPoints(1.0);
            q.setDifficulty(DifficultyLevel.EASY);
            q = questionRepository.save(q);
            outQuestions.add(q);

            Choice c1 = choiceRepository.save(new Choice(q, "A", "Correct " + i, true));
            choiceRepository.save(new Choice(q, "B", "Wrong " + i, false));
            outCorrectChoices.add(c1);

            assessmentQuestionRepository.save(new AssessmentQuestion(asm, q, i));
        }
        return asm;
    }

    @Test
    @DisplayName("Manual hold hides score, review, leaderboard, and mastery until teacher releases")
    void manualHoldHidesEverythingUntilReleased() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Held Quiz", questions, correctChoices);

        // Teacher sets MANUAL_HOLD + showLeaderboard = true
        UpdateClassAssessmentSettingRequest settingReq = new UpdateClassAssessmentSettingRequest(
                null, null, false, false, "MANUAL_HOLD", null, true);
        mockMvc.perform(put("/api/teacher/classes/{id}/assessments/{asmId}", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(settingReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultReleaseMode", is("MANUAL_HOLD")))
                .andExpect(jsonPath("$.resultsReleased", is(false)))
                .andExpect(jsonPath("$.showLeaderboard", is(true)));

        // Student starts and submits attempt
        String startResp = mockMvc.perform(post("/api/student/assessments/{id}/attempts", asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long attemptId = objectMapper.readTree(startResp).get("attemptId").asLong();

        List<Map<String, Object>> answersPayload = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            answersPayload.add(Map.of(
                    "questionId", questions.get(i).getId(),
                    "selectedChoiceId", correctChoices.get(i).getId()
            ));
        }

        mockMvc.perform(post("/api/student/attempts/{attemptId}/submit", attemptId)
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answersPayload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)));

        // Student result endpoint MUST NOT leak score or question reviews while held
        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)))
                .andExpect(jsonPath("$.score").value(nullValue()))
                .andExpect(jsonPath("$.percentage").value(nullValue()))
                .andExpect(jsonPath("$.questionReviews", hasSize(0)))
                .andExpect(jsonPath("$.topicBreakdowns", hasSize(0)));

        // Student leaderboard returns empty while held
        mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)))
                .andExpect(jsonPath("$.topEntries", hasSize(0)));

        // Student mastery must remain untouched while held
        mockMvc.perform(get("/api/student/classes/{classId}/progress", classroom.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].questionsAnswered", is(0)));

        // Teacher live leaderboard preview works even while held
        mockMvc.perform(get("/api/teacher/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)))
                .andExpect(jsonPath("$.topEntries", hasSize(1)))
                .andExpect(jsonPath("$.topEntries[0].fullName", is("Alice First")))
                .andExpect(jsonPath("$.topEntries[0].palName", is("Mochi")));

        // Teacher releases results
        mockMvc.perform(post("/api/teacher/classes/{classId}/assessments/{asmId}/release-results", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(true)));

        // Now student sees full result, leaderboard, and updated mastery!
        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(true)))
                .andExpect(jsonPath("$.percentage", is(100.0)))
                .andExpect(jsonPath("$.questionReviews", hasSize(3)));

        mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(true)))
                .andExpect(jsonPath("$.topEntries", hasSize(1)))
                .andExpect(jsonPath("$.topEntries[0].rank", is(1)))
                .andExpect(jsonPath("$.topEntries[0].currentUser", is(true)));

        mockMvc.perform(get("/api/student/classes/{classId}/progress", classroom.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].questionsAnswered", is(3)))
                .andExpect(jsonPath("$.topics[0].masteryPercent", is(100.0)));
    }

    @Test
    @DisplayName("Hard guard blocks releasing results while ungraded essays remain, even past scheduled time")
    void hardGuardBlocksReleaseWithUngradedEssays() throws Exception {
        Assessment asm = new Assessment();
        asm.setTitle("Essay Held Exam");
        asm.setDescription("Has essay");
        asm.setSubject(subject);
        asm.setCreatedBy(teacher);
        asm.setStatus(AssessmentStatus.PUBLISHED);
        asm = assessmentRepository.save(asm);

        Question essayQ = new Question();
        essayQ.setTopic(topic);
        essayQ.setType(QuestionType.ESSAY);
        essayQ.setText("Explain pointers in C.");
        essayQ.setPoints(10.0);
        essayQ.setDifficulty(DifficultyLevel.MEDIUM);
        essayQ = questionRepository.save(essayQ);

        EssayRubricCriterion crit = new EssayRubricCriterion();
        crit.setQuestion(essayQ);
        crit.setName("Clarity");
        crit.setDescription("Clear explanation");
        crit.setMaxPoints(10);
        crit.setDisplayOrder(1);
        crit = rubricCriterionRepository.save(crit);

        assessmentQuestionRepository.save(new AssessmentQuestion(asm, essayQ, 1));

        // Configure SCHEDULED with timestamp ALREADY IN THE PAST
        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("SCHEDULED");
        setting.setResultsReleaseAt(Instant.now().minus(1, ChronoUnit.HOURS));
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        // Student submits essay attempt
        String startResp = mockMvc.perform(post("/api/student/assessments/{id}/attempts", asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long attemptId = objectMapper.readTree(startResp).get("attemptId").asLong();

        mockMvc.perform(post("/api/student/attempts/{attemptId}/submit", attemptId)
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "answers", List.of(Map.of("questionId", essayQ.getId(), "textAnswer", "Pointers store memory addresses."))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)));

        // Even though scheduled time passed, results stay held because essay is ungraded
        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)));

        // Teacher trying to manually release is blocked with 400
        mockMvc.perform(post("/api/teacher/classes/{classId}/assessments/{asmId}/release-results", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("ungraded")));

        // Teacher grades the essay
        Answer essayAns = answerRepository.findByAttemptId(attemptId).get(0);
        mockMvc.perform(put("/api/teacher/classes/{classId}/attempts/{attemptId}/answers/{answerId}/grade",
                        classroom.getId(), attemptId, essayAns.getId())
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "teacherComment", "Great job!",
                                "rubricScores", List.of(Map.of("criterionId", crit.getId(), "points", 9))
                        ))))
                .andExpect(status().isOk());

        // Now scheduled release automatically unlocks since 0 ungraded essays remain!
        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(true)))
                .andExpect(jsonPath("$.score", is(9.0)));
    }

    @Test
    @DisplayName("Leaderboard ranks by first attempt, breaks ties by fastest duration, and returns #11+ currentUserEntry")
    void leaderboardRankingTieBreakAndRank11() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Ranked Sprint", questions, correctChoices);

        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, true, false);
        setting.setResultReleaseMode("IMMEDIATE");
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        Instant base = Instant.now().minus(2, ChronoUnit.HOURS);

        // Create 10 more students (11 total with student1)
        List<User> allStudents = new ArrayList<>();
        allStudents.add(student1); // will be rank #1 (100% in 60s on attempt 1, plus worse attempt 2)
        for (int i = 2; i <= 11; i++) {
            User s = getOrCreateUser("lb.rank" + i + "@test.edu", "Student #" + i, Role.STUDENT, inst);
            enrollmentRepository.save(new Enrollment(s, classroom));
            allStudents.add(s);
        }

        // Student 1: Attempt 1 -> 100% in 60s; Attempt 2 -> 0% in 10s (must be ignored!)
        saveSubmittedAttempt(student1, asm, 1, 3.0, 3.0, base, base.plusSeconds(60));
        saveSubmittedAttempt(student1, asm, 2, 0.0, 3.0, base.plusSeconds(300), base.plusSeconds(310));

        // Student 2: Attempt 1 -> 100% in 120s (loses tie-break to Student 1)
        saveSubmittedAttempt(allStudents.get(1), asm, 1, 3.0, 3.0, base, base.plusSeconds(120));

        // Students 3..11: progressively lower scores / slower times
        for (int idx = 2; idx < allStudents.size(); idx++) {
            double score = idx < 6 ? 2.0 : 1.0;
            saveSubmittedAttempt(allStudents.get(idx), asm, 1, score, 3.0, base, base.plusSeconds(60L * (idx + 1)));
        }

        String student11Token = jwtService.generateToken(allStudents.get(10));

        mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + student11Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRanked", is(11)))
                .andExpect(jsonPath("$.topEntries", hasSize(10)))
                .andExpect(jsonPath("$.topEntries[0].displayName", is("Alice F.")))
                .andExpect(jsonPath("$.topEntries[0].fullName").doesNotExist())
                .andExpect(jsonPath("$.topEntries[0].rank", is(1)))
                .andExpect(jsonPath("$.topEntries[0].durationSeconds", is(60)))
                .andExpect(jsonPath("$.topEntries[1].displayName", is("Student")))
                .andExpect(jsonPath("$.topEntries[1].rank", is(2)))
                .andExpect(jsonPath("$.currentUserEntry.rank", is(11)))
                .andExpect(jsonPath("$.currentUserEntry.currentUser", is(true)))
                .andExpect(jsonPath("$.currentUserEntry.palName").doesNotExist());
    }

    @Test
    @DisplayName("Multi-tenant & enrollment isolation returns 404 for foreign teacher or unenrolled student")
    void multiTenantIsolationReturns404() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Private Quiz", questions, correctChoices);

        mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/teacher/classes/{classId}/assessments/{asmId}/release-results", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + otherTeacherToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/teacher/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + otherTeacherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Part C: Scheduled release without essays materializes stale StudentTopicMastery on read")
    void scheduledReleaseWithoutEssaysUpdatesStaleMasteryOnRead() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Scheduled No-Essay Quiz", questions, correctChoices);

        // Configure SCHEDULED release 1 hour in the future with leaderboard ON
        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("SCHEDULED");
        setting.setResultsReleaseAt(Instant.now().plus(1, ChronoUnit.HOURS));
        setting.setResultsReleased(false);
        setting.setShowLeaderboard(true);
        setting = classAssessmentSettingRepository.save(setting);

        // Student submits 100% BEFORE scheduled release
        String startResp = mockMvc.perform(post("/api/student/assessments/{id}/attempts", asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long attemptId = objectMapper.readTree(startResp).get("attemptId").asLong();

        List<Map<String, Object>> answersPayload = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            answersPayload.add(Map.of(
                    "questionId", questions.get(i).getId(),
                    "selectedChoiceId", correctChoices.get(i).getId()
            ));
        }
        mockMvc.perform(post("/api/student/attempts/{attemptId}/submit", attemptId)
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answersPayload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)));

        // Before release: progress shows 0 answered & INSUFFICIENT_DATA
        mockMvc.perform(get("/api/student/classes/{classId}/progress", classroom.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].questionsAnswered", is(0)))
                .andExpect(jsonPath("$.topics[0].status", is("INSUFFICIENT_DATA")));

        // Simulate wall clock passing the scheduled release time (NO teacher click, NO new attempt)
        setting.setResultsReleaseAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        classAssessmentSettingRepository.save(setting);

        // Read progress: StudentTopicMastery MUST be freshly calculated (not stale 0% / INSUFFICIENT_DATA!)
        mockMvc.perform(get("/api/student/classes/{classId}/progress", classroom.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].questionsAnswered", is(3)))
                .andExpect(jsonPath("$.topics[0].masteryPercent", is(100.0)))
                .andExpect(jsonPath("$.topics[0].status", is("STRENGTH")))
                .andExpect(jsonPath("$.studyNext.topicName", is("Core Concepts")));

        // Calling a second time is idempotent and yields identical results
        mockMvc.perform(get("/api/student/classes/{classId}/progress", classroom.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topics[0].questionsAnswered", is(3)))
                .andExpect(jsonPath("$.topics[0].masteryPercent", is(100.0)))
                .andExpect(jsonPath("$.topics[0].status", is("STRENGTH")));
    }

    @Test
    @DisplayName("Part A.1: Leaderboard payload exposes only allow-listed fields (no studentId, email, institution, joinCode, mastery, or attemptId)")
    void leaderboardPayloadContainsNoSensitiveFields() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Clean Payload Quiz", questions, correctChoices);

        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("IMMEDIATE");
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        Instant base = Instant.now().minus(10, ChronoUnit.MINUTES);
        saveSubmittedAttempt(student1, asm, 1, 3.0, 3.0, base, base.plusSeconds(45));

        for (String[] req : List.of(
                new String[]{"/api/student/classes/" + classroom.getId() + "/assessments/" + asm.getId() + "/leaderboard", student1Token},
                new String[]{"/api/teacher/classes/" + classroom.getId() + "/assessments/" + asm.getId() + "/leaderboard", teacherToken}
        )) {
            String body = mockMvc.perform(get(req[0]).header("Authorization", "Bearer " + req[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.topEntries", hasSize(1)))
                    .andExpect(jsonPath("$.topEntries[0].studentId").doesNotExist())
                    .andReturn().getResponse().getContentAsString();

            assertFalse(body.contains("studentId"), "Leaderboard must not expose internal studentId");
            assertFalse(body.contains("lb.student1@test.edu"), "Leaderboard must not expose email");
            assertFalse(body.contains("TEST_INST_LB"), "Leaderboard must not expose institution code");
            assertFalse(body.contains(classroom.getJoinCode()), "Leaderboard must not expose joinCode");
            assertFalse(body.contains("needsAttention"), "Leaderboard must not expose needsAttention");
            assertFalse(body.contains("mastery"), "Leaderboard must not expose mastery fields");
            assertFalse(body.contains("attemptId"), "Leaderboard must not expose attemptId");
        }
    }

    @Test
    @DisplayName("Part B: Exact UTC boundary, timezone offset parsing, and archived class never leak unreleased scores")
    void scheduledReleaseExactUtcBoundaryAndTimezoneOffsetAndArchivedClassGating() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("UTC Boundary Quiz", questions, correctChoices);

        // 12:00:00+08:00 == 04:00:00Z UTC
        Instant releaseAtUtc = OffsetDateTime.parse("2026-12-10T12:00:00+08:00").toInstant();
        Instant oneSecondBefore = Instant.parse("2026-12-10T03:59:59Z");
        Instant exactBoundary = Instant.parse("2026-12-10T04:00:00Z");

        releaseAndLeaderboardService.setClock(Clock.fixed(oneSecondBefore, ZoneOffset.UTC));

        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("SCHEDULED");
        setting.setResultsReleaseAt(releaseAtUtc);
        setting.setResultsReleased(false);
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        String startResp = mockMvc.perform(post("/api/student/assessments/{id}/attempts", asm.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long attemptId = objectMapper.readTree(startResp).get("attemptId").asLong();

        List<Map<String, Object>> answersPayload = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            answersPayload.add(Map.of(
                    "questionId", questions.get(i).getId(),
                    "selectedChoiceId", correctChoices.get(i).getId()
            ));
        }
        mockMvc.perform(post("/api/student/attempts/{attemptId}/submit", attemptId)
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", answersPayload))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)));

        // 1 second before UTC boundary: hidden across result, catalog, progress, topic detail, classes summary, leaderboard
        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(false)))
                .andExpect(jsonPath("$.score").value(nullValue()));

        mockMvc.perform(get("/api/student/subjects/{subjectId}/assessments", subject.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + asm.getId() + ")].resultsReleased", contains(false)))
                .andExpect(jsonPath("$[?(@.id == " + asm.getId() + ")].latestAttemptScore", contains(nullValue())));

        mockMvc.perform(get("/api/student/classes/{classId}/progress/topics/{topicId}", classroom.getId(), topic.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionsAnswered", is(0)))
                .andExpect(jsonPath("$.history", hasSize(0)));

        mockMvc.perform(get("/api/student/classes")
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].oneLineStatus", is("Not started yet")));

        // Even if the class is archived while held, /subjects/{id}/assessments MUST STILL hide scores
        classroom.setStatus(ClassStatus.ARCHIVED);
        classEntityRepository.save(classroom);
        mockMvc.perform(get("/api/student/subjects/{subjectId}/assessments", subject.getId())
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + asm.getId() + ")].resultsReleased", contains(false)))
                .andExpect(jsonPath("$[?(@.id == " + asm.getId() + ")].latestAttemptScore", contains(nullValue())));

        // Restore ACTIVE and advance UTC clock to EXACT boundary (04:00:00Z == 12:00:00+08:00)
        classroom.setStatus(ClassStatus.ACTIVE);
        classEntityRepository.save(classroom);
        releaseAndLeaderboardService.setClock(Clock.fixed(exactBoundary, ZoneOffset.UTC));

        // At exact boundary: /classes summary lazily materializes mastery and shows strengths + studyNext!
        mockMvc.perform(get("/api/student/classes")
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].strengthsCount", is(1)))
                .andExpect(jsonPath("$[0].studyNext.topicName", is("Core Concepts")));

        mockMvc.perform(get("/api/student/attempts/{attemptId}/result", attemptId)
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsReleased", is(true)))
                .andExpect(jsonPath("$.percentage", is(100.0)));
    }

    @Test
    @DisplayName("Part A.4: Leaderboard query count stays constant (no N+1) for a 36-student class")
    void leaderboardQueryCountIsConstantFor36Students() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("36-Student Scale Quiz", questions, correctChoices);

        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("IMMEDIATE");
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        Instant base = Instant.now().minus(1, ChronoUnit.HOURS);
        saveSubmittedAttempt(student1, asm, 1, 3.0, 3.0, base, base.plusSeconds(30));
        for (int i = 2; i <= 36; i++) {
            User s = getOrCreateUser("lb.scale36." + i + "@test.edu", "Scale Student " + i, Role.STUDENT, inst);
            enrollmentRepository.save(new Enrollment(s, classroom));
            saveSubmittedAttempt(s, asm, 1, (i % 4), 3.0, base, base.plusSeconds(30L + i));
        }

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean prevEnabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        stats.clear();
        try {
            mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                            .header("Authorization", "Bearer " + student1Token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRanked", is(36)))
                    .andExpect(jsonPath("$.topEntries", hasSize(10)));

            long queryCount = stats.getPrepareStatementCount();
            System.out.println("MEASURED_36_STUDENT_LEADERBOARD_SQL_QUERIES=" + queryCount);
            // Auth/lookup + setting + enrollment + attempts-join-fetch + ungraded-batch + pending-scheduled check = ~10 queries max (NOT 100+ N+1!)
            assertTrue(queryCount <= 12, "Expected constant query count (<= 12) for 36 students, got " + queryCount);
        } finally {
            stats.setStatisticsEnabled(prevEnabled);
        }
    }

    @Test
    @DisplayName("Student leaderboard uses FirstName L. with duplicate disambiguation and top-3-only Pal; teacher keeps fullName")
    void studentLeaderboardUsesShortNamesTopThreePalOnlyAndDisambiguatesDuplicates() throws Exception {
        List<Question> questions = new ArrayList<>();
        List<Choice> correctChoices = new ArrayList<>();
        Assessment asm = createMcqAssessment("Privacy Display Quiz", questions, correctChoices);

        ClassAssessmentSetting setting = new ClassAssessmentSetting(classroom, asm, null, null, false, false);
        setting.setResultReleaseMode("IMMEDIATE");
        setting.setShowLeaderboard(true);
        classAssessmentSettingRepository.save(setting);

        User maria1 = getOrCreateUser("lb.maria1@test.edu", "Maria Santos", Role.STUDENT, inst);
        maria1.setPalName("Mochi");
        maria1.setPalStyle("cat");
        maria1.setPalColor("mint");
        userRepository.save(maria1);

        User juan = getOrCreateUser("lb.juan@test.edu", "Juan dela Cruz", Role.STUDENT, inst);
        juan.setPalName("Bolt");
        juan.setPalStyle("owl");
        juan.setPalColor("sky");
        userRepository.save(juan);

        User maria2 = getOrCreateUser("lb.maria2@test.edu", "Maria Salazar", Role.STUDENT, inst);
        maria2.setPalName("Pip");
        userRepository.save(maria2);

        User ana = getOrCreateUser("lb.ana@test.edu", "Ana Reyes Jr.", Role.STUDENT, inst);
        ana.setPalName("Sunny");
        ana.setPalStyle("shiba");
        ana.setPalColor("pink");
        userRepository.save(ana);

        User carlos = getOrCreateUser("lb.carlos@test.edu", "Carlos Mendoza", Role.STUDENT, inst);
        carlos.setPalName("Shadow");
        userRepository.save(carlos);

        for (User s : List.of(maria1, juan, maria2, ana, carlos)) {
            enrollmentRepository.save(new Enrollment(s, classroom));
        }

        Instant base = Instant.now().minus(30, ChronoUnit.MINUTES);
        saveSubmittedAttempt(maria1, asm, 1, 3.0, 3.0, base, base.plusSeconds(40));
        saveSubmittedAttempt(juan, asm, 1, 3.0, 3.0, base, base.plusSeconds(60));
        saveSubmittedAttempt(maria2, asm, 1, 2.0, 3.0, base, base.plusSeconds(50));
        saveSubmittedAttempt(ana, asm, 1, 2.0, 3.0, base, base.plusSeconds(80));
        saveSubmittedAttempt(carlos, asm, 1, 1.0, 3.0, base, base.plusSeconds(90));

        String anaToken = jwtService.generateToken(ana);

        // Student view: raw JSON MUST NOT contain fullName, any surname, any email, or rank 4-5 Pal details
        String studentBody = mockMvc.perform(get("/api/student/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + anaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topEntries", hasSize(5)))
                .andExpect(jsonPath("$.topEntries[0].displayName", is("Maria S.")))
                .andExpect(jsonPath("$.topEntries[0].palName", is("Mochi")))
                .andExpect(jsonPath("$.topEntries[1].displayName", is("Juan C.")))
                .andExpect(jsonPath("$.topEntries[1].palName", is("Bolt")))
                .andExpect(jsonPath("$.topEntries[2].displayName", is("Maria S. (2)")))
                .andExpect(jsonPath("$.topEntries[2].palName", is("Pip")))
                .andExpect(jsonPath("$.topEntries[3].displayName", is("Ana R.")))
                .andExpect(jsonPath("$.topEntries[3].currentUser", is(true)))
                .andExpect(jsonPath("$.topEntries[3].palName").doesNotExist())
                .andExpect(jsonPath("$.topEntries[3].palStyle").doesNotExist())
                .andExpect(jsonPath("$.topEntries[3].palColor").doesNotExist())
                .andExpect(jsonPath("$.topEntries[3].palAccessory").doesNotExist())
                .andExpect(jsonPath("$.topEntries[4].displayName", is("Carlos M.")))
                .andExpect(jsonPath("$.topEntries[4].palName").doesNotExist())
                .andExpect(jsonPath("$.currentUserEntry.displayName", is("Ana R.")))
                .andExpect(jsonPath("$.currentUserEntry.palName").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        for (String forbidden : List.of("fullName", "Santos", "Cruz", "Salazar", "Reyes", "Mendoza", "@test.edu", "Sunny", "Shadow")) {
            assertFalse(studentBody.contains(forbidden), "Student leaderboard raw JSON must not contain: " + forbidden);
        }

        // Owning teacher view: keeps full names, still omits Pal outside top 3
        mockMvc.perform(get("/api/teacher/classes/{classId}/assessments/{asmId}/leaderboard", classroom.getId(), asm.getId())
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topEntries[0].fullName", is("Maria Santos")))
                .andExpect(jsonPath("$.topEntries[0].displayName", is("Maria S.")))
                .andExpect(jsonPath("$.topEntries[0].palName", is("Mochi")))
                .andExpect(jsonPath("$.topEntries[1].fullName", is("Juan dela Cruz")))
                .andExpect(jsonPath("$.topEntries[3].fullName", is("Ana Reyes Jr.")))
                .andExpect(jsonPath("$.topEntries[3].palName").doesNotExist());
    }

    private void saveSubmittedAttempt(User student, Assessment asm, int attemptNum, double score, double maxScore, Instant startedAt, Instant submittedAt) {
        Attempt att = new Attempt();
        att.setStudent(student);
        att.setAssessment(asm);
        att.setClassId(classroom.getId());
        att.setAttemptNumber(attemptNum);
        att.setStatus(AttemptStatus.SUBMITTED);
        att.setTotalScore(score);
        att.setMaxScore(maxScore);
        att.setStartedAt(startedAt);
        att.setSubmittedAt(submittedAt);
        attemptRepository.save(att);
    }
}
