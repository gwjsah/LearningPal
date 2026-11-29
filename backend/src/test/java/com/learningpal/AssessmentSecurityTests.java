package com.learningpal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.learningpal.entity.*;
import com.learningpal.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AssessmentSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private ChoiceRepository choiceRepository;

    @Autowired
    private ClassEntityRepository classEntityRepository;

    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Autowired
    private AttemptRepository attemptRepository;

    @Autowired
    private AssessmentRepository assessmentRepository;

    @Autowired
    private ClassAssessmentSettingRepository classAssessmentSettingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String login(String email, String password) throws Exception {
        String body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void strictModeViolationsFlagAttemptAndSurfaceInTeacherViews() throws Exception {
        Institution inst = institutionRepository.findByCode("PILOT-2026").orElseThrow();

        User teacher = new User("Strict Mode Teacher", "strict.teacher@test.edu",
                passwordEncoder.encode("Password123"), Role.TEACHER, UserStatus.ACTIVE);
        teacher.setInstitution(inst);
        teacher = userRepository.save(teacher);

        User student1 = new User("Strict Student One", "strict.student1@test.edu",
                passwordEncoder.encode("Password123"), Role.STUDENT, UserStatus.ACTIVE);
        student1.setInstitution(inst);
        student1 = userRepository.save(student1);

        User student2 = new User("Strict Student Two", "strict.student2@test.edu",
                passwordEncoder.encode("Password123"), Role.STUDENT, UserStatus.ACTIVE);
        student2.setInstitution(inst);
        student2 = userRepository.save(student2);

        Subject subject = new Subject("Strict Mode Subject", "STR-101", "Testing proctored assessments", teacher);
        subject = subjectRepository.save(subject);

        Topic topic = new Topic(subject, "Proctoring Topic", "Topic for strict quiz", 1);
        topic = topicRepository.save(topic);

        Question q = new Question(topic, QuestionType.MULTIPLE_CHOICE, "What is 2 + 2?", "Basic addition.", DifficultyLevel.EASY, 1.0, teacher);
        q.setStatus(QuestionStatus.ACTIVE);
        q = questionRepository.save(q);

        Choice c1 = choiceRepository.save(new Choice(q, "A", "4", true));
        choiceRepository.save(new Choice(q, "B", "5", false));

        ClassEntity cls = new ClassEntity(inst, subject, teacher, "Strict Section A", "STRCT1");
        cls.setStatus(ClassStatus.ACTIVE);
        cls = classEntityRepository.save(cls);

        enrollmentRepository.save(new Enrollment(student1, cls));
        enrollmentRepository.save(new Enrollment(student2, cls));

        String teacherToken = login("strict.teacher@test.edu", "Password123");
        String student1Token = login("strict.student1@test.edu", "Password123");
        String student2Token = login("strict.student2@test.edu", "Password123");

        // 1. Teacher creates a Strict Mode quiz
        String createQuizPayload = String.format("""
            {
              "title": "Proctored Midterm",
              "description": "Fullscreen and focus monitored",
              "kind": "QUIZ",
              "timeLimitMinutes": 15,
              "strictMode": true,
              "questionIds": [%d]
            }
            """, q.getId());

        MvcResult createRes = mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createQuizPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.strictMode").value(true))
                .andExpect(jsonPath("$.timeLimitMinutes").value(15))
                .andReturn();

        long quizId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Publish quiz -> locked by default for every class under the subject
        mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes/" + quizId + "/publish")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Student 1 sees LOCKED and cannot start before teacher opens or schedules the class
        mockMvc.perform(post("/api/student/assessments/" + quizId + "/attempts")
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isBadRequest());

        // Teacher opens the quiz for this class section
        mockMvc.perform(put("/api/teacher/classes/" + cls.getId() + "/assessments/" + quizId)
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"locked\":false,\"allowRetakes\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // 2. Student 1 starts attempt -> sees strictMode, timeLimitMinutes, startedAt
        MvcResult startRes = mockMvc.perform(post("/api/student/assessments/" + quizId + "/attempts")
                        .header("Authorization", "Bearer " + student1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.strictMode").value(true))
                .andExpect(jsonPath("$.timeLimitMinutes").value(15))
                .andExpect(jsonPath("$.startedAt").isNotEmpty())
                .andExpect(jsonPath("$.tabSwitchCount").value(0))
                .andExpect(jsonPath("$.flagged").value(false))
                .andReturn();

        long attemptId = objectMapper.readTree(startRes.getResponse().getContentAsString()).get("attemptId").asLong();

        // 3. Another student cannot record violations on Student 1's attempt (404)
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\"}"))
                .andExpect(status().isNotFound());

        // 4. Invalid violation type returns 400
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INVALID_TYPE\"}"))
                .andExpect(status().isBadRequest());

        // 5. Record 1 paste + 2 focus violations -> still not flagged
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"PASTE_ATTEMPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasteAttemptCount").value(1))
                .andExpect(jsonPath("$.flagged").value(false));

        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tabSwitchCount").value(1))
                .andExpect(jsonPath("$.flagged").value(false));

        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"FULLSCREEN_EXIT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullscreenExitCount").value(1))
                .andExpect(jsonPath("$.totalFocusViolations").value(2))
                .andExpect(jsonPath("$.flagged").value(false));

        // 6. 3rd focus violation -> automatically flags the attempt
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tabSwitchCount").value(2))
                .andExpect(jsonPath("$.totalFocusViolations").value(3))
                .andExpect(jsonPath("$.flagged").value(true));

        // 7. Submit attempt
        String submitPayload = String.format("""
            {
              "answers": [
                { "questionId": %d, "selectedChoiceId": %d }
              ]
            }
            """, q.getId(), c1.getId());

        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitPayload))
                .andExpect(status().isOk());

        // 8. Cannot record violations after submission (400)
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + student1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\"}"))
                .andExpect(status().isBadRequest());

        // 9. Teacher sees integrity metrics in submissions roster and attempt review
        mockMvc.perform(get("/api/teacher/classes/" + cls.getId() + "/assessments/" + quizId + "/submissions")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strictMode").value(true))
                .andExpect(jsonPath("$.flaggedCount").value(1))
                .andExpect(jsonPath("$.submissions[0].flagged").value(true))
                .andExpect(jsonPath("$.submissions[0].tabSwitchCount").value(2))
                .andExpect(jsonPath("$.submissions[0].fullscreenExitCount").value(1))
                .andExpect(jsonPath("$.submissions[0].pasteAttemptCount").value(1));

        mockMvc.perform(get("/api/teacher/classes/" + cls.getId() + "/attempts/" + attemptId)
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strictMode").value(true))
                .andExpect(jsonPath("$.flagged").value(true))
                .andExpect(jsonPath("$.tabSwitchCount").value(2))
                .andExpect(jsonPath("$.fullscreenExitCount").value(1))
                .andExpect(jsonPath("$.pasteAttemptCount").value(1));
    }

    @Test
    void testSec3TimerCutoffStrictViolationAndNewClassAutoLock() throws Exception {
        long s = System.nanoTime();
        Institution inst = institutionRepository.findByCode("PILOT-2026").orElseThrow();

        User teacher = userRepository.save(new User("SEC3 Timer Teacher", "sec3.t." + s + "@test.edu",
                passwordEncoder.encode("Password123"), Role.TEACHER, UserStatus.ACTIVE, inst));
        User student = userRepository.save(new User("SEC3 Timer Student", "sec3.s." + s + "@test.edu",
                passwordEncoder.encode("Password123"), Role.STUDENT, UserStatus.ACTIVE, inst));

        Subject subject = subjectRepository.save(new Subject("SEC3 Subject " + s, "SEC3-" + s, "Desc", teacher));
        Topic topic = topicRepository.save(new Topic(subject, "SEC3 Topic", "Desc", 1));
        Question q = questionRepository.save(new Question(topic, QuestionType.MULTIPLE_CHOICE, "1 + 1?", "Two.", DifficultyLevel.EASY, 1.0, teacher));
        Choice cCorrect = choiceRepository.save(new Choice(q, "A", "2", true));
        choiceRepository.save(new Choice(q, "B", "3", false));

        ClassEntity cls1 = classEntityRepository.save(new ClassEntity(inst, subject, teacher, "Section 1 " + s, "S1_" + (s % 10000)));
        enrollmentRepository.save(new Enrollment(student, cls1));

        String teacherToken = login("sec3.t." + s + "@test.edu", "Password123");
        String studentToken = login("sec3.s." + s + "@test.edu", "Password123");

        // 1. Non-strict timed quiz (10 minutes)
        String nonStrictPayload = """
                {"title":"NonStrict Timed","description":"Timed","kind":"QUIZ","timeLimitMinutes":10,"strictMode":false,"questionIds":[%d]}
                """.formatted(q.getId());
        MvcResult createNonStrict = mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonStrictPayload))
                .andExpect(status().isCreated())
                .andReturn();
        long nonStrictQuizId = objectMapper.readTree(createNonStrict.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes/" + nonStrictQuizId + "/publish")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/teacher/classes/" + cls1.getId() + "/assessments/" + nonStrictQuizId)
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"locked\":false,\"allowRetakes\":true}"))
                .andExpect(status().isOk());

        MvcResult startRes = mockMvc.perform(post("/api/student/assessments/" + nonStrictQuizId + "/attempts")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isCreated())
                .andReturn();
        long attemptId = objectMapper.readTree(startRes.getResponse().getContentAsString()).get("attemptId").asLong();

        // Violation endpoint refuses non-strict attempts (400)
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/violations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"TAB_SWITCH\"}"))
                .andExpect(status().isBadRequest());

        // Backdate startedAt > 10m + 30s grace -> submit rejected with 400
        Attempt att = attemptRepository.findById(attemptId).orElseThrow();
        att.setStartedAt(Instant.now().minusSeconds(10 * 60L + 60L));
        attemptRepository.save(att);

        String submitBody = """
                {"answers":[{"questionId":%d,"selectedChoiceId":%d}]}
                """.formatted(q.getId(), cCorrect.getId());
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Time limit exceeded")));

        // Within 30s grace (10m + 10s) -> accepted with timedOut == false
        att.setStartedAt(Instant.now().minusSeconds(10 * 60L + 10L));
        attemptRepository.save(att);
        mockMvc.perform(post("/api/student/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(submitBody))
                .andExpect(status().isOk());
        assertFalse(attemptRepository.findById(attemptId).orElseThrow().isTimedOut());

        // 2. SEC3-006: Strict-mode quiz published before new section -> publish sets allowRetakes=false & new class auto-locks
        String strictPayload = """
                {"title":"Strict Exam","description":"Locked","kind":"QUIZ","timeLimitMinutes":15,"strictMode":true,"questionIds":[%d]}
                """.formatted(q.getId());
        MvcResult createStrict = mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(strictPayload))
                .andExpect(status().isCreated())
                .andReturn();
        long strictQuizId = objectMapper.readTree(createStrict.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/teacher/subjects/" + subject.getId() + "/quizzes/" + strictQuizId + "/publish")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk());
        Assessment strictAssessment = assessmentRepository.findById(strictQuizId).orElseThrow();
        ClassAssessmentSetting cls1Setting = classAssessmentSettingRepository
                .findByClassEntityAndAssessment(cls1, strictAssessment).orElseThrow();
        assertFalse(cls1Setting.isAllowRetakes());
        assertTrue(cls1Setting.isLocked());

        // Create new class Section 2 on teacher-owned subject -> existing published quizzes auto-locked
        MvcResult newClsRes = mockMvc.perform(post("/api/teacher/classes")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Section 2 " + s + "\",\"subjectId\":" + subject.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        long cls2Id = objectMapper.readTree(newClsRes.getResponse().getContentAsString()).get("id").asLong();
        ClassEntity cls2 = classEntityRepository.findById(cls2Id).orElseThrow();
        ClassAssessmentSetting cls2Setting = classAssessmentSettingRepository
                .findByClassEntityAndAssessment(cls2, strictAssessment).orElseThrow();
        assertTrue(cls2Setting.isLocked());
        assertFalse(cls2Setting.isAllowRetakes());
    }
}
