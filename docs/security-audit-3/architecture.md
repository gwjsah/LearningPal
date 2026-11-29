# LearningPal Architecture & Security Baseline (Audit 3)

## 1. Product, Principals & Protected Resources
LearningPal is a multi-institution educational mastery, diagnostic assessment, and study-companion web platform (Spring Boot 3.3.4 / Java 25 + React/Vite SPA). It serves five principal trust levels:
- **Anonymous**: Can access `/api/auth/login`, `/api/auth/signup` (student or pending-teacher only), and static public landing content.
- **STUDENT (`ROLE_STUDENT`)**: Joins active classes via 6-character institution-scoped join codes, views class materials/assessments, takes quizzes (including `strictMode` proctored and timed quizzes), views own results/mastery/resources, customizes Study Pal preferences (`PATCH /api/student/pal`), and submits ratings/usability surveys.
- **TEACHER (`ROLE_TEACHER`)**: Must be approved (`ACTIVE`) by an institution admin. Owns private subjects, topics, questions (`MULTIPLE_CHOICE`, `ENUMERATION`, `ESSAY`), quizzes, uploaded PDF/DOCX resources, AI drafting jobs, classroom sections, essay rubric grades/AI suggestions, student interventions, and blind Validation Lab labeling.
- **ADMIN (`ROLE_ADMIN`)**: Institution-scoped administrator managing teacher approvals/rejections, user deactivation/reactivation within their institution, class teacher reassignment, and institution-wide ratings/survey/validation aggregates.
- **SUPER_ADMIN (`ROLE_SUPER_ADMIN`)**: Platform-level operator managing institutions and global user listing/deactivation/reactivation, explicitly excluded from tenant-scoped teacher/validation/content endpoints.

Protected resources include tenant-private curricula (subjects, topics, questions, answer keys, rubrics, study notes, PDF/DOCX files), student attempts/grades/interventions, teacher-only AI grade suggestions and model-answer notes, blind validation ground-truth labels, JWT signing keys, and optional Gemini API credentials.

## 2. Settled Security Decisions
- Cross-tenant or cross-owner object access returns **HTTP 404** (never 403) via `TenantAccess` and service checks. Accepted **HTTP 403** exceptions: Spring Security role-prefix checks on `/api/student/**`, `/api/teacher/**`, `/api/admin/**`, `/api/super/**`, and `getActiveTeacher()` role checks.
- Diagnostic mastery is strictly deterministic and rule-based; AI may only suggest essay rubric scores, and only teacher-confirmed scores update `finalScore` and `StudentTopicMastery`. Students never see AI suggestions, answer keys/rubrics before grading, or validation data.
- Validation Lab remains blind (no `MasteryStatus`, scores, or system predictions during teacher labeling); synthetic labels remain segregated from teacher labels.
- Secrets reside solely in untracked `.env` or untracked `application.properties`, never in git, logs, endpoints, or frontend bundles.
- The application is not publicly deployed; optional cloud LLM usage (Google Gemini Interactions API) with demo data is accepted.

## 3. Tech Stack & Build/Test Limits
- **Backend**: Maven (`mvnw.cmd`), Spring Boot `3.3.4`, Spring Security `6.3.3`, Spring Data JPA / Hibernate `6.5.3`, MySQL 8 (prod/local) and H2 in-memory MySQL mode (`test` profile), JJWT `0.12.6`, PDFBox `3.0.8`, Apache POI `5.5.1`. Baseline: `.\mvnw.cmd test` ran **223 tests (0 failures, 0 errors, 4 `@Disabled` skipped)**.
- **Frontend**: React 18, React Router, Vite `5.4.21`, `esbuild@0.21.5`, Tailwind CSS. `npm run build` succeeds locally; `npm audit` reports 2 dev-only advisories in `esbuild`/`vite` (`GHSA-67mh-4wv8-2f99`, fixed only via breaking Vite 8 upgrade).
- **Local execution constraints**: Offline test execution uses `test` profile with H2 and `FakeLlmClient` / mock HTTP clients. Live PDFBox/POI CPU contention and stalled local LM Studio socket cleanup require isolated stress/mock-socket checks (`LEAD-NV-001`, `LEAD-NV-002`).

## 4. Entry Surfaces & Trust Boundaries
- **Auth & Config (`/api/auth/**`, `SecurityConfig`, `JwtService`, Seeders, `.env.example`)**: Stateless HS256 JWT verified in `JwtAuthFilter` against live `UserStatus.ACTIVE`. `.env` imported via `spring.config.import`.
- **Admin & SuperAdmin (`/api/admin/**`, `/api/super/**`)**: Role-guarded URL prefixes plus `TenantAccess.requireSameInstitution` for `ADMIN` and platform-wide `User` lifecycle mutations for `SUPER_ADMIN`.
- **Student Assessment, Pal & Progress (`/api/student/**`)**: Enrollment-scoped class/subject access, strict-mode violation logging, timed submission & `GradingService`/`EnumerationNormalizer`, rule-based `GapAnalysisService`, `StudentResourceService`, and `StudentPalController`.
- **Teacher Content, Roster, Grading & AI (`/api/teacher/**`)**: `TenantAccess.requireOwnedSubject` / `requireOwnedClass`, `TeacherFileService` / `DocumentExtractionService` (magic bytes, ZIP limits, UUID storage keys), `TeacherAiService` / `AiGenerationWorkerService` / `LmStudioClient` (LM Studio & Gemini `x-goog-api-key`), `AiGradeSuggestionService`, `ValidationService`.
- **Measurement & Frontend (`SurveyController`, `Admin*Controller`, `frontend/src/**`)**: CSV formula escaping, role-guarded SPA routing (`ProtectedRoute`), and `localStorage` JWT/draft handling.

## 5. Prior Audit Re-Check Summary
Audit 3 re-checked `docs/SECURITY_AUDIT_2.md` (`SEC2-001`..`011`) and `docs/SECURITY_AUDIT_PAL.md`:
- **Confirmed Fixed**: `SEC2-002` (rotated local JWT secret), `SEC2-003` (ASCII `-3`/`+5`/`50%`/`.5`), `SEC2-004` (ungraded essay `explanation` suppressed), `SEC2-005` (`AdminService.deactivateUser` tenant check ordered first), `SEC2-006` (`ValidationService` foreign `topicId` returns 404).
- **Partially Fixed / Open**: `SEC2-001` (local `application.properties` now `${GEMINI_API_KEY:}`, real key never in git history — only dummy string `"AIzaSySECRET_..."` in `7a8ae13` — though historical `database_backup.sql` / old test JWT secret remain in older git history), `SEC2-007` (Vite/esbuild dev advisory remains, deferred), `SEC2-008` (matrix updated partially, but 6 routes still missing and stale items remain), `SEC2-009` (local rate limit restored to 5 and `future.cancel(true)` added, shared `Semaphore(1)` remains), `SEC2-010` (essay student delimiter & `@Max(100)` added, but document section delimiters and Java-side draft bounds missed), `SEC2-011` (explicit CSP/Referrer/Permissions headers and landing copy still missing).

## 6. Companion Selection
Selected companions from `ATTACK-CLASSES.md`:
- `WEB-PROTOCOL-AND-AUTH.md` (JWT, login throttling, security headers, role guards)
- `DATA-ISOLATION-AND-LIFECYCLE.md` (multi-tenant 404 isolation, user/quiz/attempt state machines, cross-section bleed)
- `AI-AND-LLM.md` (prompt delimiter sanitization, untrusted LLM schema/bounds parsing, suggestion isolation, Gemini key hygiene)
- `CLIENT-SIDE.md` (`localStorage` cleanup, tab sync, strict-mode proctoring UI, URL scheme checks)
- `RESOURCE-EXHAUSTION-AND-AVAILABILITY.md` (login map memory bounds, DOCX zip-bomb stream reading, AI rate limits, extraction pools)
- `SUPPLY-CHAIN-AND-RELEASE.md` (`.env.example`/`application.properties.example`, `npm audit`, `mvn dependency:tree`, git secret history)
