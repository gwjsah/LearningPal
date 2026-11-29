# LearningPal Security Audit 3 — Findings Detail

Each confirmed and rejected item below cites verified file paths and line numbers at baseline commit `bc3e72e659b88b959af9f930c3a5f6029554a25b`. See [findings.json](findings.json) for machine-validated schema records.

## Confirmed Findings

### SEC3-001 (High) — Cross-tenant topic & resource leakage in `GapAnalysisService`
- **Locations:** `GapAnalysisService.java:201`, `GapAnalysisService.java:215`, `GapAnalysisService.java:343-431`
- **Issue:** `getTopicProgressDetailForClass` verifies `classId` enrollment, then calls `topicRepository.findById(topicId)` without checking `topic.getSubject().equals(classroom.getSubject())`, returning any tenant's topic title, description, missed-question metadata, and attached resources (`200 OK`). In addition, `getStudentProgress` (auto-called from Settings) and the `classroom.getSubject() == null` fallback call `topicRepository.findAllByOrderByDisplayOrderAsc()` globally.
- **Remediation:** Enforce `topic.getSubject() != null && classroom.getSubject() != null && topic.getSubject().getId().equals(classroom.getSubject().getId())` (`404 Resource not found`) in `getTopicProgressDetailForClass`; filter `getStudentProgress` to enrolled subjects belonging to the caller's institution (`List.of()` when none).

### SEC3-002 (High) — Cross-subject & untagged-resource `ResourceProgress` IDOR in `StudentResourceService`
- **Locations:** `StudentResourceService.java:58-80`, `93-114`, `120-168`
- **Issue:** `markCompleteInClass` / `markIncompleteInClass` never verify that `resource`'s subject equals `classroom.getSubject()`, nor require `EnrollmentStatus.ACTIVE` when completing. Legacy `markComplete` / `markIncomplete` resolve `subject` only via `resource.getTopic()`, so untagged uploaded files (`resource.getSubject() != null`, `topic == null`) evaluate `subject == null` and bypass both institution isolation and enrollment verification.
- **Remediation:** Add `resolveSubject(Resource)` (`resource.getSubject()` fallback `resource.getTopic().getSubject()`), enforce `ACTIVE` enrollment + exact class-subject match in `*InClass` methods, and require non-null subject + matching institution + enrolled student in legacy overloads (`404` on mismatch).

### SEC3-003 (High) — User status state-machine bypass in `AdminService` & `SuperAdminService`
- **Locations:** `SuperAdminService.java:134-155`, `AdminService.java:60-97,126-162`, `AdminHome.jsx:748-777`, `SuperAdminDashboard.jsx:801-827`
- **Issue:** `reactivateUser` unconditionally sets `UserStatus.ACTIVE` on `PENDING`, `REJECTED`, or `SUPER_ADMIN` accounts without checking `status == DEACTIVATED` (or `Role.SUPER_ADMIN`). `deactivateUser` allows deactivating `PENDING`/`REJECTED` rows; `approveTeacher`/`rejectTeacher` skip `status == PENDING` check. UI tables render `Deactivate` on pending/rejected users.
- **Remediation:** Require strict transitions (`ACTIVE -> DEACTIVATED`, `DEACTIVATED -> ACTIVE`, `PENDING -> ACTIVE/REJECTED`, never `SUPER_ADMIN`, ordering `requireSameInstitution` first in `AdminService`) and gate frontend action buttons by exact user status.

### SEC3-004 (Medium) — Template placeholders bypass startup secret/password guards
- **Locations:** `.env.example:19,31-35`, `application.properties.example:8,15-19,33,107-111`, `JwtService.java:29`, `AdminUserSeeder.java:55`, `SuperAdminSeeder.java:55`, `DemoDataPopulator.java:208`
- **Issue:** `.env.example` provides a 46-byte `CHANGE_ME_GENERATE_WITH_OPENSSL_RAND_BASE64_32` secret, `>= 8`-char `CHANGE_ME_MIN_8_CHARS` passwords, and `APP_SEED_DEMO_ENABLED=true`. Seeders/JWT only check length or exact `REPLACE_WITH_STRONG_PASSWORD`, letting unmodified template configs boot cleanly. `application.properties.example` comments out `spring.config.import` and lacks `${...}` bindings.
- **Remediation:** Reject `CHANGE_ME*`, `REPLACE_WITH*`, and `YOUR_*` prefixes in `JwtService` and seeders; blank template credentials and enable `.env` import in config templates (without modifying untracked `.env` or `application.properties`).

### SEC3-005 (Medium, Safe Default = 30s grace) — Quiz timer bypass, missing submit checks & proctoring gaps
- **Locations:** `StudentAssessmentService.java:360-426`, `CreateQuizRequest.java:20`, `UpdateQuizRequest.java:20`, `TakeAssessment.jsx:299,743,765`
- **Issue:** `submitAttempt` allows hours-late submissions to receive full credit while setting `timedOut=true` with 0s jitter grace; lacks submit-time `PUBLISHED`, `ACTIVE` class/enrollment, lock, and `availableUntil` checks; `recordViolation` does not check `isStrictMode()`; quiz DTOs lack timer `@Min(1) @Max(1440)`; `TakeAssessment.jsx` spoofs `isFullscreen=true` on catch even when fullscreen is supported and omits `onDrop`.
- **Remediation:** Apply 30s grace hard cutoff on timer and `availableUntil`, require `PUBLISHED` + active/unlocked class state on submit, enforce `isStrictMode()` on violations, bound `timeLimitMinutes` `1..1440`, and harden `TakeAssessment.jsx`.

### SEC3-006 (Medium) — Missing new-class quiz lock, strictMode retake default & section bleed
- **Locations:** `TeacherClassService.java:166-169`, `TeacherContentService.java:957`, `StudentAssessmentService.java:141-290`, `EnrollmentRepository.java:48`, `StudentClassService.java`
- **Issue:** Creating a new class on a teacher-owned subject with published quizzes omits `ClassAssessmentSetting(locked=true)`; `publishQuiz` defaults `allowRetakes=true` even for `strictMode`; attempts and `AssessmentAccess` leak across class sections; concurrent `joinClass` lacks row locking before scalar `findActiveClassByStudentAndSubject`.
- **Remediation:** Initialize locked `ClassAssessmentSetting` rows on `createClass` when `subject.getOwner() != null`, set `allowRetakes = !strictMode` on `publishQuiz`, scope attempts/access to active class/teacher, serialize `joinClass` with pessimistic user lock, and return ordered first result in `EnrollmentRepository`.

### SEC3-007 (Medium) — Validation fallback leakage & Survey `surveyVersion` ballot stuffing
- **Locations:** `ValidationService.java:144,438,451,1135,1154`, `MeasurementSurveyService.java:91-97,131,210`
- **Issue:** Validation fallback queries skip `ClassroomIsNull`, risking cross-class label overwrite or wrong-class mastery for re-enrolled students. `submitSurvey` accepts arbitrary client `surveyVersion`, allowing one user to spam responses across versions to meet the institutional `>= 5` `MET` gate.
- **Remediation:** Restrict `ValidationService` fallbacks to `ClassroomIsNull` methods; pin `CURRENT_SURVEY_VERSION` (`"v1"`) on submission and admin reporting.

### SEC3-008 (Medium) — Attempted quiz mutation via Archive & in-place `IN_PROGRESS` choice deletion
- **Locations:** `TeacherContentService.java:510,900,1075`
- **Issue:** `updateQuiz` unlocks structural question editing when archived (`status == PUBLISHED && attemptCount > 0`); `updateQuestion` deletes choices in place when `answerRepository.existsByQuestion` is false despite `IN_PROGRESS` attempts; `setQuizQuestions` throws 500 on duplicate/null `questionIds`.
- **Remediation:** Lock quiz question changes when `PUBLISHED || attemptCount > 0`; trigger question versioning when referenced by any attempt; reject null/duplicate `questionIds` with `400`.

### SEC3-009 (Medium) — `EnumerationNormalizer` strips C operators and Unicode minus
- **Locations:** `EnumerationNormalizer.java:34-87`
- **Issue:** Strips C pointer/address/format/preprocessor/decrement symbols (`*ptr`, `&x`, `%d`, `#include`, `i--`) and strips Unicode en-dash (`–3` -> `3`).
- **Remediation:** Normalize Unicode minus dashes before digits to `'-'` and limit stripping to decorative punctuation while preserving C/math operators.

### SEC3-010 (Medium) — Cross-tenant ID oracles, pre-role `503`, AI delimiter & numeric bounds
- **Locations:** `TeacherAiService.java:118-133`, `AiPromptBuilder.java:94,116`, `AiResponseParser.java`, `TeacherClassService.java`, `TeacherFileService.java`, `TeacherContentService.java`, `GradingService.java`, `MeasurementRatingService.java`, `ApproveSelectedRequest.java`
- **Issue:** Pre-role `503` in `createJob`, distinguishable missing vs foreign ID messages/statuses, unstripped `SECTION_START`/`SECTION_END` markers, unbounded AI/draft rubric `maxPoints` / `points` / `choice` length, and nullable `draftIds` list items.
- **Remediation:** Run teacher/ownership checks before `503`, unify missing vs foreign error messages (preserving documented `400` contracts on payload IDs and `404` on paths), strip section delimiters, and enforce bounds.

### SEC3-011 (Low) — Missing `/api/survey/**` matcher & Isolation Matrix drift
- **Locations:** `SecurityConfig.java:77`, `docs/ISOLATION_MATRIX.md`, `IsolationMatrixTests.java:904`
- **Issue:** Filter chain relies on `.anyRequest().authenticated()` for `/api/survey/**`; matrix/tests omit 6 new routes and reference removed `POST /api/super/admins`.
- **Remediation:** Add `.requestMatchers("/api/survey", "/api/survey/**").hasAnyRole("STUDENT", "TEACHER")`, sync matrix rows, and add matching `IsolationMatrixTests`.

### SEC3-012 (Low) — Auth brute-force map/timing, Pal PATCH clobber, DOCX ZIP header trust, AI/file races & DTO bounds
- **Locations:** `AuthService.java:41,140,201`, `DocumentExtractionService.java:168`, `AiGradeSuggestionService.java:91`, `AiGenerationWorkerService.java:259`, `TeacherFileService.java:378`, DTOs/Controllers
- **Remediation:** Cap `loginAttempts` + constant-time dummy BCrypt check; preserve null fields on partial `updateStudentPal`; always stream-count ZIP entry bytes; count failed essay suggestion calls toward hourly quota; re-check cancel before final COMPLETED save; return `409` on deleting files with active jobs; enforce `@Size`/`@Valid`/control-char rejection.

### SEC3-013 (Low) — Security headers, SPA logout/tab cleanup, broken suggest URL, unsafe `href`, AI copy
- **Locations:** `SecurityConfig.java:51-82`, `AuthContext.jsx:34-41,124-136`, `teacherService.js:245`, `SubjectDashboard.jsx:916`, `TeacherSubjectDetail.jsx:2371`, `content.js:118-121`
- **Remediation:** Add CSP/Referrer-Policy/Permissions-Policy headers, purge `lp_attempt_draft_*` & `learningpal_pal_ach_*` on logout + `storage` sync, fix `/teacher/subjects/suggest`, validate `^https?://` on link `href`s, and update honesty copy.

### SEC3-014 (Low, DEFERRED) — Dev-only Vite/esbuild advisory (`GHSA-67mh-4wv8-2f99`)
- **Locations:** `frontend/package.json`, `frontend/package-lock.json:2195,4362`
- **Reason Deferred:** Remediation requires breaking major upgrade `vite@5` -> `vite@8`, out of scope for patch remediation; affects local Vite dev server only.

## Rejected Candidates
- **REJECTED-001:** Claimed live Gemini key in git history (`7a8ae13`) — verified only dummy test fixture `"AIzaSySECRET_SUPER_SECRET_TOKEN_DO_NOT_LEAK_998877"`.
- **REJECTED-002:** Claimed JPQL/SQL injection — all queries bind named parameters and search filtering is done safely in Java streams.
- **REJECTED-003:** Claimed upload path traversal — filenames use `UUID.randomUUID()` + allowlisted extension under `.normalize().startsWith(storageRoot)`.
- **REJECTED-004:** Claimed AI essay suggestions bypass teacher grading — AI suggestions never touch `finalScore`, `totalScore`, or `StudentTopicMastery`.
