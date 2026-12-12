# LearningPal Frontend — Complete Feature-by-Feature Data Flow

> **Companion to [PRESENTATION_GUIDE.md](PRESENTATION_GUIDE.md):** This file contains the full, verified end-to-end call chains for every frontend feature, grouped by role. Every hop was traced directly in `frontend/src/` and `backend/src/main/java/com/learningpal/`.

---

## 1. Public & Authentication Features

### 1.1 Landing Page & Interactive Demo
- **Feature & Route:** Landing Page & Interactive Demo (`/`).
- **Role & Guard:** Public (`/` in `App.jsx`; no `ProtectedRoute`).
- **Trigger:** Page load, role/subject/tab click, or Paper/Chalkboard toggle.
- **Call chain:** `LandingPage` -> `Navbar` / `Hero` / `HowItWorks` / `InteractiveDemo` / `PalShowcase` / `FinalCTA` -> `useSearchParams` (`?demo=`, `?demoSubject=`, `?demoTab=`) + `demoContent` (`frontend/src/data/content.js`) -> `evaluateProgressPal()` (`palEngine.js`) -> static UI render (no backend API call).
- **Request:** None (static data + URL query params).
- **Response:** Curated student/teacher mock data from `demoContent`; no loading/error states needed.
- **Side effects:** Updates URL search params via `setSearchParams(..., { replace: true })`; theme toggle updates `ThemeContext` + `localStorage('learningpal_theme')`.
- **Files:** `frontend/src/pages/LandingPage.jsx`, `frontend/src/components/InteractiveDemo.jsx`, `frontend/src/data/content.js`, `frontend/src/utils/palEngine.js`.
- **Analogy:** A museum display model—interactive to touch, zero connection to the live vault.

### 1.2 Login
- **Feature & Route:** User Login (`/login`).
- **Role & Guard:** Public; if already authenticated, `useEffect` redirects to `getRoleHome(user.role)`.
- **Trigger:** Form submit (`handleSubmit`).
- **Call chain:** `Login` -> `useAuth().login()` (`AuthContext`) -> `authService.login()` -> `apiRequest('/auth/login', POST)` -> `AuthController.login()` -> `AuthService.login()` -> `{ token, user }`.
- **Request:** JSON `{ email, password }`.
- **Response:** `200 OK` `{ token, user }` stored in `localStorage('learningpal_token')` + `AuthContext` state (`setToken`, `setUser`). `401` (bad credentials) or `403` (`PENDING`/`REJECTED` teacher via `AccountStatusException`) displays inline `role="alert"` `serverError`.
- **Side effects:** `navigate(getRoleHome(response.user?.role), { replace: true })`.
- **Files:** `frontend/src/pages/Login.jsx`, `frontend/src/context/AuthContext.jsx`, `frontend/src/services/authService.js`, `frontend/src/services/api.js`, `backend/.../controller/AuthController.java`.
- **Analogy:** Swiping your badge at the front desk to get a signed day pass and directions to your floor.

### 1.3 Signup (Student & Teacher Awaiting Approval)
- **Feature & Route:** User Registration (`/signup`).
- **Role & Guard:** Public; redirects if already authenticated (unless `teacherPendingSuccess` is true).
- **Trigger:** Form submit after client-side `validate()` (`PASSWORD_REGEX`, email format, confirm password, institution code).
- **Call chain:** `Signup` -> `useAuth().signup()` (`AuthContext`) -> `authService.signup()` -> `apiRequest('/auth/signup', POST)` -> `AuthController.signup()` -> `AuthService.signup()` -> `{ token, user, message }`.
- **Request:** JSON `{ fullName, email, institutionCode, password, role, palName?, palStyle?, palColor? }` (`institutionCode` uppercased).
- **Response:**
  - **Student:** `token` returned → saved to `localStorage` + `AuthContext` → redirects to `/student`.
  - **Teacher:** `token: null`, `user.status = 'PENDING'` → `setTeacherPendingSuccess(true)` shows "Awaiting Admin Approval" card instead of logging in.
  - **Errors:** `409` duplicate email, `404`/`400` invalid institution code → inline `serverError` banner.
- **Side effects:** Student immediately enters `/student`; Teacher stays on `/signup` confirmation screen.
- **Files:** `frontend/src/pages/Signup.jsx`, `frontend/src/context/AuthContext.jsx`, `frontend/src/services/authService.js`, `backend/.../controller/AuthController.java`.

### 1.4 Session Restore & Logout
- **Feature & Route:** Global App Mount & Logout (all routes).
- **Role & Guard:** Runs in `AuthProvider` wrapping `BrowserRouter`.
- **Trigger:** App mount (`useEffect`), cross-tab `storage` event, or Logout button click.
- **Call chain (restore):** `AuthProvider` -> `authService.me()` -> `apiRequest('/auth/me', GET)` -> `AuthController.getCurrentUser()` -> `AuthService.getCurrentUser()` -> `UserDto`.
- **Request:** `Authorization: Bearer <learningpal_token>`.
- **Response:** `UserDto` sets `user` state; `loading` flips `false` so `ProtectedRoute` unblocks. On error/401, clears `learningpal_token` + `clearClientSessionArtifacts()` (`sessionStorage`, `lp_attempt_draft_*`, etc.).
- **Side effects:** `logout()` clears storage + sets `token=null`, `user=null`, triggering `ProtectedRoute` redirect to `/login`.
- **Files:** `frontend/src/context/AuthContext.jsx`, `frontend/src/components/ProtectedRoute.jsx`, `frontend/src/services/authService.js`, `backend/.../controller/AuthController.java`.

---

## 2. Student Portal Features (`ProtectedRoute allowedRole="STUDENT"`)

### 2.1 My Classes & Overall Summary
- **Feature & Route:** Student Desk (`/student`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load (`useEffect` -> `loadClasses()`).
- **Call chain:** `StudentSubjectsHome` -> `Promise.all([studentService.getClasses(), studentService.getProgress()])` -> `GET /api/student/classes` & `GET /api/student/progress` -> `StudentClassController.getStudentClasses()` & `StudentProgressController.getProgress()` -> `StudentClassService` & `GapAnalysisService` -> `[StudentClassSummaryDto], StudentProgressResponseDto`.
- **Request:** Bearer JWT; no body.
- **Response:** Populates `classes` and `overallProgress`. Loading shows `NotebookLoader`; empty shows Join Class CTA; `401` calls `logout()` + `/login`; other errors show `role="alert"` retry banner.
- **Side effects:** Reads/writes `localStorage('learningpal_survey_dismissed_v1')` for the optional survey banner.
- **Files:** `frontend/src/pages/StudentSubjectsHome.jsx`, `frontend/src/services/studentService.js`, `backend/.../controller/StudentClassController.java`, `backend/.../controller/StudentProgressController.java`.

### 2.2 Join Class by Code
- **Feature & Route:** Join Class Modal inside `/student`.
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Submit 6-character alphanumeric code (`handleJoinSubmit`).
- **Call chain:** `StudentSubjectsHome` -> `studentService.joinClass(code)` -> `POST /api/student/classes/join` -> `StudentClassController.joinClass()` -> `StudentClassService.joinClass()` -> `StudentClassSummaryDto`.
- **Request:** JSON `{ code }` (sanitized uppercase 6 chars).
- **Response:** Prepends/updates `classes` state, closes modal, shows `actionNotice`, focuses newly joined card. Special errors: `404` invalid code, `409` already enrolled or archived, `429` rate limit exceeded (too many failed join attempts) → inline `joinError`.
- **Side effects:** Calls `loadClasses()` or updates state + focuses new card via `newlyJoinedCardRef`.
- **Files:** `frontend/src/pages/StudentSubjectsHome.jsx`, `frontend/src/services/studentService.js`, `backend/.../controller/StudentClassController.java`.

### 2.3 Class Workspace, Study Next & Study Materials
- **Feature & Route:** Class Workspace (`/student/classes/:classId` and legacy `/student/subjects/:subjectId`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load (`useEffect` on `[subjectId, classId]`).
- **Call chain:** `SubjectDashboard` -> `studentService.getClassWorkspace(classId)` (or `resolveClassForSubject(subjectId)` -> redirect) -> `Promise.all([getSubjectAssessments, getClassProgress, getClassStudyMaterials])` -> `GET /api/student/classes/{classId}`, `/subjects/{subjectId}/assessments`, `/classes/{classId}/progress`, `/classes/{classId}/materials` -> `StudentClassController`, `StudentAssessmentController`, `StudentProgressController` -> workspace + assessments + progress + materials DTOs.
- **Request:** Path params `classId` or `subjectId`.
- **Response:** Splits assessments into Diagnostic vs Topic Quizzes, filters `priorityGaps` (`status === 'GAP'`), renders Study Materials. `403`/`404` shows enrollment error; partial failure of progress/materials sets `downloadError` warning without crashing the page.
- **Side effects:** Registers Study Pal mood via `usePalMoment(...)`; archived classes (`!workspace.canAttempt`) lock new attempts.
- **Files:** `frontend/src/pages/SubjectDashboard.jsx`, `frontend/src/services/studentService.js`, `frontend/src/components/FloatingPal.jsx`.

### 2.4 Download Class Study File (PDF/DOCX)
- **Feature & Route:** File Download button inside `/student/classes/:classId` & `/student/classes/:classId/progress/topics/:id`.
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Click Download on a file resource.
- **Call chain:** `SubjectDashboard` / `TopicProgressDetail` -> `studentService.downloadClassFile(classId, fileId, filename)` (or `apiDownload(res.downloadUrl, filename)`) -> `apiDownload()` (`api.js`) -> `GET /api/student/classes/{classId}/files/{fileId}/download` -> `StudentClassController.downloadClassFile()` -> `StudentResourceService` -> binary `InputStreamResource`.
- **Request:** Path params `classId`, `fileId`; Bearer JWT.
- **Response:** Browser Blob download using `Content-Disposition` filename; error sets `downloadError`.
- **Side effects:** Creates & revokes temporary `window.URL.createObjectURL(blob)`.
- **Files:** `frontend/src/pages/SubjectDashboard.jsx`, `frontend/src/pages/TopicProgressDetail.jsx`, `frontend/src/services/api.js`, `backend/.../controller/StudentClassController.java`.

### 2.5 Taking a Quiz (Start, Violations, Auto-Save Draft, Submit)
- **Feature & Route:** Take Assessment (`/student/classes/:classId/assessments/:id/take`, `/student/subjects/:subjectId/assessments/:id/take`, `/student/assessments/:id/take`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load (`startAttempt`), strict-mode focus/fullscreen/paste events (`recordViolation`), answer click (`localStorage`), timer expiry or Submit button (`handleSubmit`).
- **Call chain:**
  1. Load: `TakeAssessment` -> `studentService.startAttempt(id)` -> `POST /api/student/assessments/{id}/attempts` -> `StudentAssessmentController.startAttempt()` -> `StudentAssessmentService` -> `StartAttemptResponseDto`.
  2. Violation: `TakeAssessment` -> `studentService.recordViolation(attemptId, type)` -> `POST /api/student/attempts/{attemptId}/violations` -> `ViolationSummaryDto`.
  3. Submit: `TakeAssessment` -> `handleSubmit()` -> `studentService.submitAttempt(attemptId, answers)` -> `POST /api/student/attempts/{attemptId}/submit` -> `StudentAssessmentController.submitAttempt()` -> `StudentAssessmentService` + `GradingService` + `GapAnalysisService` -> `SubmitAttemptResponse`.
- **Request:** `startAttempt`: empty POST; `recordViolation`: `{ type: 'TAB_SWITCH' | 'FULLSCREEN_EXIT' | 'PASTE_ATTEMPT' }`; `submitAttempt`: `{ answers: [{ questionId, selectedChoiceId?, textAnswer? }] }`.
- **Response:** `startAttempt` returns questions, `startedAt`, `timeLimitMinutes`, `strictMode`. `submitAttempt` returns `{ attemptId }`; `401` logs out; other errors set `submitError` (auto-timeout opens confirm modal for retry).
- **Side effects:** Saves/restores draft answers in `localStorage('lp_attempt_draft_${attemptId}')` and clears on submit; 1s `setInterval` anchored to server `startedAt`; navigates to `/result` with `{ replace: true }`.
- **Files:** `frontend/src/pages/TakeAssessment.jsx`, `frontend/src/services/studentService.js`, `backend/.../controller/StudentAssessmentController.java`.

### 2.6 Quiz Results, Explanations & Class Leaderboard
- **Feature & Route:** Attempt Result & Leaderboard (`/student/classes/:classId/attempts/:id/result`, `/student/subjects/...`, `/student/attempts/:id/result`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load (`loadResult`), tab switch (`?tab=leaderboard`), or Retry Leaderboard click.
- **Call chain:** `AttemptResult` -> `studentService.getAttemptResult(id)` -> `GET /api/student/attempts/{id}/result` -> `StudentAssessmentController.getResult()` -> `AttemptResultDto`. If `resultsReleased !== false && showLeaderboard && validClassId` -> `studentService.getClassAssessmentLeaderboard(classId, assessmentId)` -> `GET /api/student/classes/{classId}/assessments/{assessmentId}/leaderboard` -> `AssessmentReleaseAndLeaderboardService` -> `AssessmentLeaderboardDto`.
- **Request:** Path params `id` (attemptId), `classId`, `assessmentId`.
- **Response:** If `resultsReleased === false`, renders "Results Pending Release" card (hides scores/answers/leaderboard). Otherwise renders scorecard, filterable `questionReviews` (rendered safely without `dangerouslySetInnerHTML`), and `AssessmentLeaderboard` (Top-10 podium + private `#11+` card).
- **Side effects:** Updates Study Pal via `usePalMoment(evaluateAttemptPal(...))`.
- **Files:** `frontend/src/pages/AttemptResult.jsx`, `frontend/src/components/AssessmentLeaderboard.jsx`, `frontend/src/services/studentService.js`, `backend/.../controller/StudentAssessmentController.java`.

### 2.7 Overall / Class Progress & Study Pal Achievements
- **Feature & Route:** Student Progress (`/student/classes/:classId/progress`, `/student/subjects/:subjectId/progress`, `/student/progress`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load (`useEffect` on `[classId, subjectId]`).
- **Call chain:** `StudentProgress` -> `studentService.getClassProgress(classId)` (or `getSubjectProgress` / `getProgress`) -> `GET /api/student/classes/{classId}/progress` -> `StudentProgressController.getClassProgress()` -> `GapAnalysisService` -> `StudentProgressResponseDto`.
- **Request:** Optional `classId` or `subjectId`.
- **Response:** Renders topic cards (`StatusBadge`, `TrendIndicator`, `MasteryBar`) and Pal Diary/Achievements (`palEngine.js`). Empty state when `!hasAnyAttempts`.
- **Side effects:** `detectNewlyUnlockedAchievement()` stores unlocked achievement keys in `localStorage('learningpal_pal_ach_*')` and triggers `usePalMoment` toast.
- **Files:** `frontend/src/pages/StudentProgress.jsx`, `frontend/src/components/MasteryPrimitives.jsx`, `frontend/src/utils/palEngine.js`, `backend/.../controller/StudentProgressController.java`.

### 2.8 Topic Detail, Mistake Analysis, Mark Completed & Helpfulness Ratings
- **Feature & Route:** Topic Progress Detail (`/student/classes/:classId/progress/topics/:id`, `/student/subjects/...`, `/student/progress/topics/:id`).
- **Role & Guard:** `STUDENT` via `ProtectedRoute`.
- **Trigger:** Page load, "Mark Completed" toggle, Download button, or 1–5 star rating submit.
- **Call chain:**
  - Load: `TopicProgressDetail` -> `studentService.getClassTopicProgress(classId, id)` (or `getTopicProgress(id)`) -> `GET /api/student/classes/{classId}/progress/topics/{topicId}` -> `StudentProgressController.getClassTopicProgressDetail()` -> `TopicProgressDetailDto`.
  - Complete/Uncomplete: `studentService.completeResource(resId, classId)` / `uncompleteResource(...)` -> `POST`/`DELETE /api/student/classes/{classId}/resources/{resourceId}/complete` -> `StudentClassController` -> `StudentResourceService`.
  - Ratings: `studentService.rateTopicFeedback(topicId, { rating, comment })` / `rateResource(resId, { rating, comment })` -> `PUT /api/student/topics/{topicId}/feedback-rating` & `PUT /api/student/resources/{resourceId}/rating` -> `StudentRatingController` -> `MeasurementRatingService`.
- **Request:** Resource completion: empty POST/DELETE; Ratings: JSON `{ rating (1–5), comment }`.
- **Response:** Updates `topicData` completion flags and rating state in place; `401` redirects to `/login`; download/action errors show inline banners.
- **Side effects:** Optimistic/post-response state update + `usePalMoment`.
- **Files:** `frontend/src/pages/TopicProgressDetail.jsx`, `frontend/src/services/studentService.js`, `backend/.../controller/StudentProgressController.java`, `backend/.../controller/StudentRatingController.java`.

---

## 3. Shared Authenticated Features

### 3.1 In-App Usability Survey
- **Feature & Route:** Usability Survey (`/feedback/survey`).
- **Role & Guard:** `STUDENT` or `TEACHER` (`ProtectedRoute allowedRole={['STUDENT', 'TEACHER']}`).
- **Trigger:** Page load (`fetchSurvey`), Likert radio clicks, form submit (`handleSubmit`).
- **Call chain:** `UsabilitySurvey` -> `surveyService.getSurveyStatus()` / `submitSurvey()` -> `GET`/`POST /api/survey` -> `SurveyController` -> `MeasurementSurveyService` -> `SurveyStatusDto` / `{ message }`.
- **Request:** POST JSON `{ surveyVersion, answers (map of itemKey -> 1..5), comment }`.
- **Response:** Renders role-specific Likert items; if already submitted, shows thank-you state. Missing answers trigger client-side `submitError`. *(Note: does not explicitly catch `401` to call `logout()`.)*
- **Side effects:** Sets `submitted = true` on `200 OK`.
- **Files:** `frontend/src/pages/UsabilitySurvey.jsx`, `frontend/src/services/surveyService.js`, `backend/.../controller/SurveyController.java`.

### 3.2 Settings & Personal Preferences
- **Feature & Route:** Settings (`/settings`).
- **Role & Guard:** `STUDENT`, `TEACHER`, `ADMIN`, `SUPER_ADMIN` (`ProtectedRoute`).
- **Trigger:** Save Display Name, Save Study Pal, or toggle Paper/Chalkboard theme.
- **Call chain:**
  - Profile: `Settings` -> `useAuth().updateProfile({ fullName })` -> `authService.updateProfile()` -> `PATCH /api/auth/profile` -> `AuthController.updateProfile()` -> `UserDto`.
  - Pal (Student only): `Settings` -> `useAuth().updatePal({...})` -> `studentService.updatePal()` -> `PATCH /api/student/pal` -> `StudentPalController` -> `UserDto`.
  - Achievements (Student only): `Settings` -> `studentService.getProgress()` -> `GET /api/student/progress`.
- **Request:** JSON `{ fullName }` or `{ palName, palStyle, palColor, palEnabled, palQuietInQuiz, palAccessory }`.
- **Response:** Updates `AuthContext` `user` globally and shows `InlineNotice` (`role="status"` or `role="alert"`).
- **Side effects:** Theme toggle updates `ThemeContext` + `localStorage('learningpal_theme')`.
- **Files:** `frontend/src/pages/Settings.jsx`, `frontend/src/context/AuthContext.jsx`, `frontend/src/context/ThemeContext.jsx`, `frontend/src/services/studentService.js`.

### 3.3 Floating Study Pal Companion
- **Feature & Route:** Floating Study Pal widget (mounted globally in `App.jsx`, hidden on public/quiz/settings routes or when `palEnabled === false`).
- **Role & Guard:** Authenticated `STUDENT` (`FloatingPal.jsx`).
- **Trigger:** Page registers `usePalMoment(moment)` on mount/update, or user clicks avatar bubble.
- **Call chain:** Page -> `usePalMoment(moment)` -> `PalContext.setMoment` -> `FloatingPal` reads `moment` + `getPalProfile(user)` -> renders speech bubble.
- **Request/Response:** Pure client-side context + `sessionStorage('learningpal_pal_seen_*')` for `onceKey` deduplication.
- **Side effects:** Auto-dismisses bubble after `6000ms` via `setTimeout` with cleanup; unmounting page clears `moment`.
- **Files:** `frontend/src/components/FloatingPal.jsx`, `frontend/src/components/PalAvatar.jsx`, `frontend/src/utils/palEngine.js`.

### 3.4 Not Found Fallback
- **Feature & Route:** 404 Page (`*` catch-all in `App.jsx`).
- **Role & Guard:** Public; links back to `getRoleHome(user?.role)` or `/`.
- **Call chain:** Unmatched route -> `<NotFound />` (no API calls).
- **Files:** `frontend/src/pages/NotFound.jsx`, `frontend/src/App.jsx`.

---

## 4. Teacher Portal Features (`ProtectedRoute allowedRole="TEACHER"`)

### 4.1 Teacher Desk & Create Class
- **Feature & Route:** Teacher Home (`/teacher`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load (`loadData`), Copy Join Code, or Create Class modal submit (`handleCreateSubmit`).
- **Call chain:**
  - Load: `TeacherHome` -> `Promise.all([teacherService.getClasses(), teacherService.getTeacherSubjects()])` -> `GET /api/teacher/classes` & `/api/teacher/subjects` -> `TeacherClassController.getTeacherClasses()` & `TeacherSubjectController.getMySubjects()` -> `[TeacherClassDto], [TeacherSubjectDto]`.
  - Create: `TeacherHome` -> `teacherService.createClass({ subjectName, name, subjectId })` -> `POST /api/teacher/classes` -> `TeacherClassController.createClass()` -> `TeacherClassService` -> `TeacherClassDto`.
- **Request:** JSON `{ subjectName, name, subjectId }` (validates non-empty `name` ≤ 60 chars).
- **Response:** Prepends/reloads class cards with generated 6-char join code; `401` logs out; modal error sets `createError`.
- **Side effects:** Closes modal and displays `successToast`.
- **Files:** `frontend/src/pages/TeacherHome.jsx`, `frontend/src/services/teacherService.js`, `backend/.../controller/TeacherClassController.java`.

### 4.2 Class Cockpit (5 Tabs, Roster, Overview Chart, Settings, Interventions, Ratings)
- **Feature & Route:** Teacher Class Detail (`/teacher/classes/:id?tab=overview|students|assessments|interventions|ratings`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load, tab switch (`useSearchParams`), regenerate join code, toggle enrollment, archive class, assessment schedule/unlock modal, or log/update intervention modal.
- **Call chain:**
  - Load: `TeacherClassDetail` -> `Promise.all([getClassDetail, getClassRoster, getClassOverview, getClassAssessments, getClassInterventions, getClassRatingsSummary])` -> `GET /api/teacher/classes/{id}`, `/roster`, `/overview`, `/assessments`, `/interventions`, `/ratings-summary` -> `TeacherClassController` & `TeacherRatingController` -> `TeacherClassService` & `MeasurementRatingService`.
  - Mutations: `regenerateJoinCode` (`POST .../regenerate-code`), `toggleEnrollment` (`PUT .../enrollment`), `archiveClass` (`PUT .../archive`), `updateClassAssessmentSetting` (`PUT .../assessments/{aid}`), `unlockStudentAssessment` (`POST .../unlock-student`), `createIntervention` (`POST .../students/{sid}/interventions`), `updateIntervention` (`PUT .../interventions/{iid}`).
- **Request:** Path param `id`; JSON bodies `{ open }`, `{ availableFrom, availableUntil, allowRetakes }`, `{ studentId, reason, extendedUntil }`, `{ topicId, type, note, followUpDate, status }`.
- **Response:** Props passed down to `ClassOverviewTab` (Recharts `BarChart`), `ClassStudentsTab`, `ClassAssessmentsTab`, `ClassInterventionsTab`, `ClassRatingsTab`. `404` (including cross-tenant IDs) displays "Class not found"; `401` redirects to `/login`.
- **Side effects:** Reloads relevant class slices after mutations; tab selection persists in URL `?tab=`.
- **Files:** `frontend/src/pages/TeacherClassDetail.jsx`, `frontend/src/pages/class-tabs/*.jsx`, `frontend/src/services/teacherService.js`, `backend/.../controller/TeacherClassController.java`.

### 4.3 Assessment Submissions, Release Controls & Leaderboard Preview
- **Feature & Route:** Assessment Submissions (`/teacher/classes/:classId/assessments/:assessmentId/submissions`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load, search/status filter, "Release Results" click, or "Leaderboard Preview" toggle.
- **Call chain:**
  - Load: `TeacherAssessmentSubmissions` -> `teacherService.getAssessmentSubmissions(classId, assessmentId)` -> `GET /api/teacher/classes/{classId}/assessments/{assessmentId}/submissions` -> `TeacherClassController.getAssessmentSubmissions()` -> `TeacherAssessmentSubmissionsDto`.
  - Release: client guard checks `data.needsGradingCount > 0` (opens `showUngradedGuardModal`) -> `teacherService.releaseAssessmentResults(classId, assessmentId)` -> `POST .../release-results` -> `AssessmentReleaseAndLeaderboardService` -> `TeacherClassAssessmentDto`.
  - Preview: `teacherService.getClassAssessmentLeaderboard(classId, assessmentId)` -> `GET .../leaderboard` -> `AssessmentLeaderboardDto`.
- **Request:** Path params `classId`, `assessmentId`.
- **Response:** Paginated submissions table; `409` if ungraded essays remain on backend; `404` if not teacher's class.
- **Side effects:** Reloads submissions + leaderboard preview after release.
- **Files:** `frontend/src/pages/TeacherAssessmentSubmissions.jsx`, `frontend/src/components/AssessmentLeaderboard.jsx`, `frontend/src/services/teacherService.js`, `backend/.../controller/TeacherClassController.java`.

### 4.4 Student Diagnostic Detail (Teacher View)
- **Feature & Route:** Teacher Student Detail (`/teacher/classes/:classId/students/:studentId`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load or log/update intervention on that student.
- **Call chain:** `TeacherStudentDetail` -> `teacherService.getStudentDetail(classId, studentId)` -> `GET /api/teacher/classes/{classId}/students/{studentId}` -> `TeacherClassController.getStudentDetail()` -> `TeacherClassService` -> `TeacherStudentDetailDto`.
- **Request:** Path params `classId`, `studentId`.
- **Response:** Student topic masteries, missed diagnostic questions, completed resources, attempt history, and interventions. `404` on invalid/foreign tenant; `401` redirects to `/login`.
- **Side effects:** Creating/updating an intervention refetches `getStudentDetail`.
- **Files:** `frontend/src/pages/TeacherStudentDetail.jsx`, `frontend/src/services/teacherService.js`, `backend/.../controller/TeacherClassController.java`.

### 4.5 Attempt Review, Grade Override & AI Essay Suggestion
- **Feature & Route:** Teacher Attempt Review (`/teacher/classes/:classId/students/:studentId/attempts/:attemptId`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load, Save Grade Override / Rubric Score, Request AI Essay Suggestion, or Discard Suggestion.
- **Call chain:**
  - Load: `TeacherAttemptReview` -> `Promise.all([teacherService.getAttemptReview(classId, attemptId), aiService.getStatus()])` -> `GET /api/teacher/classes/{classId}/attempts/{attemptId}` & `/api/teacher/ai/status` -> `TeacherClassController` & `TeacherAiController`.
  - Grade: `teacherService.gradeAnswer(classId, attemptId, answerId, { teacherScore, teacherComment, rubricScores })` -> `PUT .../answers/{answerId}/grade` -> `GradeAnswerResponseDto`.
  - AI Suggest / Discard: `teacherService.suggestEssayGrade(...)` / `discardEssaySuggestion(...)` -> `POST .../ai-suggest` or `POST .../discard` -> `AiGradeSuggestionService` -> `AiGradeSuggestionDto`.
- **Request:** JSON `{ teacherScore, teacherComment, rubricScores }`.
- **Response:** Updates `editForms` and recalculates attempt score & mastery; `503` if AI service unavailable when clicking AI Suggest.
- **Side effects:** Refetches/updates answer state in place.
- **Files:** `frontend/src/pages/TeacherAttemptReview.jsx`, `frontend/src/services/teacherService.js`, `frontend/src/services/aiService.js`, `backend/.../controller/TeacherClassController.java`.

### 4.6 Validation Lab (Hub, Blind Labeling, Report & CSV Export)
- **Feature & Routes:**
  - Hub: `/teacher/classes/:classId/validation` (`TeacherValidationHub`)
  - Blind Labeling: `/teacher/classes/:classId/validation/students/:studentId` (`TeacherValidationLabeling`)
  - Report: `/teacher/classes/:classId/validation/report` (`TeacherValidationReport`)
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load, save topic label (`WEAK` / `NOT_WEAK` / `UNCERTAIN`), toggle `source`/`includeStale`, or Export CSV.
- **Call chain:**
  - Hub: `TeacherValidationHub` -> `teacherService.getValidationStudents(classId)` -> `GET /api/teacher/classes/{classId}/validation/students` -> `TeacherValidationController` -> `ValidationService`.
  - Labeling: `TeacherValidationLabeling` -> `getValidationStudentDetail` (`GET .../students/{studentId}`) & `saveValidationLabel` (`PUT .../topics/{topicId}` with `{ label, note }`).
  - Report: `TeacherValidationReport` -> `ValidationReportView` -> `getValidationReport` (`GET .../report?source=&includeStale=`) & `downloadValidationExport` (`GET .../export`).
- **Request:** Query params `source`, `includeStale`; PUT JSON `{ label, note }`.
- **Response:** Blind topic evidence (scores hidden to prevent bias), confusion matrix / Cohen's kappa / precision / recall / F1, or CSV download. *(Note: `downloadValidationExport` uses raw `fetch` bypassing `apiDownload`, and validation pages do not handle `401` explicitly.)*
- **Files:** `frontend/src/pages/TeacherValidationHub.jsx`, `frontend/src/pages/TeacherValidationLabeling.jsx`, `frontend/src/pages/TeacherValidationReport.jsx`, `frontend/src/components/ValidationReportView.jsx`, `backend/.../controller/TeacherValidationController.java`.

### 4.7 My Subjects Directory
- **Feature & Route:** Teacher Subjects (`/teacher/subjects`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load, Create/Edit/Archive/Delete subject.
- **Call chain:** `TeacherSubjects` -> `teacherService.getTeacherSubjects()` / `createSubject()` / `updateSubject()` / `archiveSubject()` / `deleteSubject()` -> `GET/POST/PUT/DELETE /api/teacher/subjects` -> `TeacherSubjectController` -> `TeacherContentService` -> `[TeacherSubjectDto]`.
- **Request:** JSON `{ name, description }`.
- **Response:** Updates `subjects` list; `409` if deleting a subject in use; `401` redirects to `/login`.
- **Files:** `frontend/src/pages/TeacherSubjects.jsx`, `frontend/src/services/teacherService.js`, `backend/.../controller/TeacherSubjectController.java`.

### 4.8 Subject Content Studio (Topics, Questions, Quizzes, Link Resources, File Upload, AI Drafting)
- **Feature & Route:** Teacher Subject Detail (`/teacher/subjects/:subjectId`).
- **Role & Guard:** `TEACHER` via `ProtectedRoute`.
- **Trigger:** Page load (`loadAll`), CRUD on Topics/Questions/Quizzes/Link Resources, PDF/DOCX upload, or AI Question Drafting flow.
- **Call chain:**
  - Load: `TeacherSubjectDetail` -> `Promise.all([getSubject, getTopics, getQuestions, getQuizzes, getResources, getFiles, aiService.getStatus])` -> `TeacherSubjectController`, `TeacherFileController`, `TeacherAiController`.
  - Topics / Questions / Quizzes / Links: `teacherService.*` -> `/api/teacher/subjects/{subjectId}/topics|questions|quizzes|resources` (includes question duplication/versioning & retirement, quiz publish/unpublish/duplicate).
  - File Upload: `TeacherSubjectDetail` -> validates PDF/DOCX -> `new FormData()` -> `teacherService.uploadFile(subjectId, formData)` -> `POST /api/teacher/subjects/{subjectId}/files` -> `TeacherFileController.uploadFile()` -> `TeacherFileService` + `DocumentExtractionService` -> `TeacherFileDto`.
  - AI Drafting:
    1. Start: `aiService.createJob(subjectId, fileId, data)` -> `POST /api/teacher/subjects/{subjectId}/files/{fileId}/ai/generate` -> `TeacherAiController.createJob()` -> `AiGenerationJobDto`.
    2. Poll (every 2s via `useEffect` + `setInterval`): `aiService.getJob(jobId)` -> `GET /api/teacher/ai/jobs/{jobId}`.
    3. Review & Act: `aiService.getDrafts(jobId)` -> `updateDraft` (`PATCH /api/teacher/ai/drafts/{id}`) / `approveDraft` (`POST .../approve`) / `rejectDraft` (`POST .../reject`) / `approveSelected` (`POST .../approve-selected`).
- **Request:** `FormData` (`file`, `title`, `description?`, `topicId?`)—`api.js` omits `Content-Type` header so browser sets multipart boundary. AI job JSON `{ topicId, questionType, count }`.
- **Response:**
  - `413` if file exceeds 10 MB (`MaxUploadSizeExceededException`); `503` if local LLM unavailable; `429` if upload/AI rate-limited.
  - Approved drafts convert into live `TeacherQuestionDto` items in the Question Bank.
- **Side effects:** Polling `useEffect` cleans up `clearInterval(timer)` on unmount or terminal job status (`COMPLETED`/`FAILED`/`CANCELLED`); approving drafts refreshes question list.
- **Files:** `frontend/src/pages/TeacherSubjectDetail.jsx`, `frontend/src/components/EnumerationQuestionEditor.jsx`, `frontend/src/components/EssayRubricEditor.jsx`, `frontend/src/components/CreateQuizModal.jsx`, `frontend/src/services/teacherService.js`, `frontend/src/services/aiService.js`, `backend/.../controller/TeacherSubjectController.java`, `backend/.../controller/TeacherFileController.java`, `backend/.../controller/TeacherAiController.java`.

---

## 5. Admin & Super Admin Features

### 5.1 Admin Portal (Pending Teacher Approvals, User Directory, Class Reassignment)
- **Feature & Route:** Admin Home (`/admin?tab=users|classes`).
- **Role & Guard:** `ADMIN` via `ProtectedRoute`.
- **Trigger:** Page load, Approve/Reject pending teacher, Deactivate/Reactivate user, or Reassign class teacher.
- **Call chain:** `AdminHome` -> `adminService.getPendingTeachers()`, `getUsers()`, `getClasses()`, `approveTeacher()`, `rejectTeacher()`, `deactivateUser()`, `reactivateUser()`, `reassignClassTeacher()` -> `/api/admin/**` -> `AdminController` -> `AdminService`.
- **Request:** Path param `id`; PUT JSON `{ teacherId }` for reassignment.
- **Response:** Updates local lists + shows `actionNotice`. *(Note: `AdminHome` does not explicitly check `err.status === 401`.)*
- **Files:** `frontend/src/pages/AdminHome.jsx`, `frontend/src/services/adminService.js`, `backend/.../controller/AdminController.java`.

### 5.2 Admin Validation Report
- **Feature & Route:** Institution Validation Report (`/admin/validation`).
- **Role & Guard:** `ADMIN` via `ProtectedRoute`.
- **Trigger:** Page load or `source`/`includeStale` filter change.
- **Call chain:** `AdminValidationReport` -> `ValidationReportView` -> `adminService.getValidationReport(source, includeStale)` -> `GET /api/admin/validation/report?source=&includeStale=` -> `AdminValidationController` -> `ValidationService` -> `ValidationReportDto`.
- **Files:** `frontend/src/pages/AdminValidationReport.jsx`, `frontend/src/components/ValidationReportView.jsx`, `frontend/src/services/adminService.js`, `backend/.../controller/AdminValidationController.java`.

### 5.3 Admin Evaluation Dashboard (Ratings, SUS Survey & CSV Exports)
- **Feature & Route:** Admin Evaluation Dashboard (`/admin/evaluation`).
- **Role & Guard:** `ADMIN` via `ProtectedRoute`.
- **Trigger:** Page load or Download CSV Export click.
- **Call chain:** `AdminEvaluationDashboard` -> `Promise.all([getRatingsSummary, getSurveySummary, getValidationReport])` -> `GET /api/admin/ratings/summary`, `/api/admin/survey/summary`, `/api/admin/validation/report` -> `AdminRatingController`, `AdminSurveyController`, `AdminValidationController`. Exports call `downloadRatingsExport()` & `downloadSurveyExport()` (`GET /api/admin/ratings/export`, `/api/admin/survey/export`).
- **Response:** Renders SUS & helpfulness summaries; CSV buttons trigger Blob download. *(Note: `downloadRatingsExport` and `downloadSurveyExport` bypass `apiDownload()` with raw `fetch`.)*
- **Files:** `frontend/src/pages/AdminEvaluationDashboard.jsx`, `frontend/src/services/adminService.js`, `backend/.../controller/AdminRatingController.java`, `backend/.../controller/AdminSurveyController.java`.

### 5.4 Super Admin Console (Institutions & Platform User Directory)
- **Feature & Route:** Super Admin Dashboard (`/super?tab=institutions|users`).
- **Role & Guard:** `SUPER_ADMIN` via `ProtectedRoute`.
- **Trigger:** Page load, Create Institution modal submit, filter users, or Deactivate/Reactivate user.
- **Call chain:** `SuperAdminDashboard` -> `superAdminService.getInstitutions()`, `createInstitution()`, `getUsers(filters)`, `deactivateUser()`, `reactivateUser()` -> `/api/super/**` -> `SuperAdminController` -> `SuperAdminService`.
- **Request:** Create Institution JSON `{ name, code?, adminFullName, adminEmail, adminPassword }`.
- **Response:** Updates `institutions` / `users` lists; `409` on duplicate institution code/admin email; `401` redirects to `/login`.
- **Files:** `frontend/src/pages/SuperAdminDashboard.jsx`, `frontend/src/services/superAdminService.js`, `backend/.../controller/SuperAdminController.java`.
