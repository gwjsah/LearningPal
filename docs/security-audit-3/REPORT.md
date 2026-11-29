# LearningPal Security Audit 3 Report

**Target Ref:** `bc3e72e659b88b959af9f930c3a5f6029554a25b`  
**Audit Run ID:** `learningpal-audit-3`  
**Prior Audits Re-Checked:** [SECURITY_AUDIT_2.md](../SECURITY_AUDIT_2.md) (`SEC2-001`..`SEC2-011`), [SECURITY_AUDIT_PAL.md](../SECURITY_AUDIT_PAL.md)

## 1. Executive Summary & Triage

Baseline verification before edits:
- **Backend Tests (`.\mvnw.cmd test`):** `223` tests run, `0` failures, `0` errors, `4` skipped (`@Disabled` live LLM tests).
- **Maven Dependency Tree (`.\mvnw.cmd dependency:tree`):** Clean (`Spring Boot 3.3.4`, `Spring Security 6.3.3`, `PDFBox 3.0.8`, `POI 5.5.1`, `commons-compress 1.28.0`, `commons-io 2.21.0`, `jjwt 0.12.6`).
- **Frontend Audit (`npm audit`):** `2` dev-only advisories (`1` moderate, `1` high) in `esbuild <=0.24.2` / `vite <=6.4.3` (`GHSA-67mh-4wv8-2f99`), remediable only via breaking upgrade to `vite@8` (**DEFERRED**).
- **Git & Secrets Hygiene:** `432` tracked files, zero `.env`, `application.properties`, `.sql`, or `.pem`/`.key` files tracked. Exhaustive regex scan of `git rev-list --all` confirmed **zero real Google Gemini `AIzaSy` keys** anywhere in git history (commit `7a8ae13` only introduced test fixture `"AIzaSySECRET_SUPER_SECRET_TOKEN_DO_NOT_LEAK_998877"`). Legacy commits (`274a4b9`, `c7a32f9`, `de69c1c`) retain historical `database_backup.sql` and an old test JWT hex string (flagged for optional owner history scrub, out of scope here).

### Triage Buckets

- **MUST FIX (12 Confirmed Findings):** `SEC3-001`, `SEC3-002`, `SEC3-003`, `SEC3-004`, `SEC3-006`, `SEC3-007`, `SEC3-008`, `SEC3-009`, `SEC3-010`, `SEC3-011`, `SEC3-012`, `SEC3-013`.
- **DECIDE -> Safe Default Applied (1 Confirmed Finding):** `SEC3-005` — Safe default: enforce a strict **30-second network grace** past `timeLimitMinutes` and `availableUntil` on `submitAttempt` (submissions `<= 30s` past deadline succeed with `timedOut = false` to tolerate `00:00` client auto-submit jitter; `> 30s` throws `400`).
- **NEEDS VALIDATION (2 Leads):** `LEAD-NV-001` (concurrent PDF/DOCX worker contention), `LEAD-NV-002` (stalled LM Studio socket behavior under `Thread.interrupt()`).
- **DEFERRED / OUT OF SCOPE:** `SEC3-014` (`vite@5` -> `vite@8` breaking upgrade), optional historical git history scrub (`274a4b9`/`c7a32f9`/`de69c1c`), product trade-offs preserving existing tested contracts (`StudentPalTests` allows cosmetic accessory equipping without server mastery gate; post-submit review continues returning `acceptedAnswers` and graded `ESSAY` explanations).

## 2. Findings Summary Table

| ID | Severity | Verdict | Triage | Summary | Status |
|---|---|---|---|---|---|
| SEC3-001 | High | Confirmed | MUST FIX | `GapAnalysisService` leaks cross-tenant topic metadata/resources & `getStudentProgress` queries all tenants' topics | FIXED |
| SEC3-002 | High | Confirmed | MUST FIX | `StudentResourceService` allows cross-subject & untagged-resource `ResourceProgress` IDOR without enrollment | FIXED |
| SEC3-003 | High | Confirmed | MUST FIX | `SuperAdminService` / `AdminService` `reactivateUser` approves `PENDING`/`REJECTED` teachers & lacks `SUPER_ADMIN` guard | FIXED |
| SEC3-004 | Medium | Confirmed | MUST FIX | `.env.example` placeholders bypass `JwtService` / seeder guards; `application.properties.example` comments `.env` import | FIXED |
| SEC3-005 | Medium | Confirmed | DECIDE (30s grace) | Unenforced quiz timer cutoff, missing submit lock/window/status checks, non-strict violations, fullscreen spoof / missing `onDrop` | FIXED |
| SEC3-006 | Medium | Confirmed | MUST FIX | New teacher classes omit published quiz locks, `publishQuiz` defaults `allowRetakes=true` for strictMode, section bleed & join race | FIXED |
| SEC3-007 | Medium | Confirmed | MUST FIX | `ValidationService` fallback queries omit `ClassroomIsNull`; `MeasurementSurveyService` lets client forge `surveyVersion` | FIXED |
| SEC3-008 | Medium | Confirmed | MUST FIX | `ARCHIVE -> UPDATE -> PUBLISH` swaps attempted quiz questions; `updateQuestion` edits in place with `IN_PROGRESS` attempts | FIXED |
| SEC3-009 | Medium | Confirmed | MUST FIX | `EnumerationNormalizer` strips C operators (`*`, `&`, `%`, `#`, `--`) and Unicode minus (`–3`) | FIXED |
| SEC3-010 | Medium | Confirmed | MUST FIX | Missing-vs-foreign ID error oracles, pre-role `503` in `createJob`, unstripped `SECTION_START`/`END`, unbounded rubric/choice | FIXED |
| SEC3-011 | Low | Confirmed | MUST FIX | `SecurityConfig` omits `/api/survey/**` matcher; `ISOLATION_MATRIX.md` & `IsolationMatrixTests` drifted from active routes | FIXED |
| SEC3-012 | Low | Confirmed | MUST FIX | Unbounded `loginAttempts` + BCrypt timing, partial Pal PATCH reset, ZIP header trust, failed-suggestion quota bypass, cancel/delete races, DTO bounds | FIXED |
| SEC3-013 | Low | Confirmed | MUST FIX | Missing CSP/Referrer/Permissions headers, incomplete logout/tab storage cleanup, broken `/suggest` URL, `href` scheme guard, AI copy | FIXED |
| SEC3-014 | Low | Confirmed | DEFERRED | Dev-only `esbuild <=0.24.2` / `vite <=6.4.3` advisory (`GHSA-67mh-4wv8-2f99`, requires Vite 8) | DEFERRED |
| LEAD-NV-001 | — | Needs Validation | NEEDS VALIDATION | Unbounded `CompletableFuture.runAsync` PDF/DOCX extraction contention | NEEDS VALIDATION |
| LEAD-NV-002 | — | Needs Validation | NEEDS VALIDATION | Global `Semaphore(1)` + `Thread.interrupt()` on stalled local LM Studio HTTP sockets | NEEDS VALIDATION |

## 3. SEC2-001 .. SEC2-011 Re-Check

| Prior ID | Audit 3 Re-Check Result |
|---|---|
| `SEC2-001` | Local `application.properties` fixed (`${GEMINI_API_KEY:}`); git history verified clean of real `AIzaSy` keys (`REJECTED-001`). |
| `SEC2-002` | Fixed locally (`${APP_JWT_SECRET}`); template weakness addressed in `SEC3-004` (**FIXED**). |
| `SEC2-003` | ASCII numeric/percent signs fixed; C operators & Unicode minus fixed via `SEC3-009` (**FIXED**). |
| `SEC2-004` | **FIXED** (`StudentAssessmentService` suppresses ungraded `ESSAY` explanation). |
| `SEC2-005` | **FIXED** (`AdminService.deactivateUser` runs `requireSameInstitution` before role/self checks; extended to `reactivateUser` in `SEC3-003`). |
| `SEC2-006` | Core `ValidationService` fixed (`404`); matrix note & sibling error oracles fixed via `SEC3-010`, `SEC3-011` (**FIXED**). |
| `SEC2-007` | Still open (dev-only Vite/esbuild advisory) -> `SEC3-014` (**DEFERRED**). |
| `SEC2-008` | Synchronized `docs/ISOLATION_MATRIX.md` & `IsolationMatrixTests` via `SEC3-011` (**FIXED**). |
| `SEC2-009` | `future.cancel(true)` & local job quota fixed; essay-suggestion failure quota & cancel race fixed via `SEC3-012` (**FIXED**; `LEAD-NV-002` open for live socket stall). |
| `SEC2-010` | Student essay delimiters fixed; `SECTION_START`/`SECTION_END` & Java draft bounds fixed via `SEC3-010` (**FIXED**). |
| `SEC2-011` | CSP/Referrer/Permissions headers & landing AI copy fixed via `SEC3-013` (**FIXED**). |

## 4. Post-Remediation Verification

- **Backend Test Suite (`.\mvnw.cmd test`):** `233` tests run, `0` failures, `0` errors, `4` skipped (`229` executed & passed + `4` `@Disabled` live LLM tests), up from `223` baseline tests (`+10` new regression tests: `testSec3TopicAndProgressCrossTenantIsolation`, `testSec3ResourceCompletionPalAndLifecycleGuards`, `testSec3TimerCutoffStrictViolationAndNewClassAutoLock`, `testSec3CrossClassValidationLabelIsolation`, `testSec3SurveyVersionBallotStuffingBlocked`, `testSec3ArchiveQuizLockAttemptedQuestionVersioningAndDuplicateIds`, `testSec3EnumerationPreservesCOperatorsAndUnicodeMinus`, `testSec3AiPreAuth503DelimiterSanitizationAndBounds`, `testSec3FailedSuggestionCountsTowardHourlyLimit`, `testSec3DeleteBlockedDuringActiveAiJobAndSpoofedDocxZipBomb`).
- **Frontend Production Build (`npm run build`):** Exited `0` (`✓ 2711 modules transformed`, built in `8.79s`).
- **Audit Schema Validation:** `validate-findings.cjs` and `validate-coverage-ledger.cjs` both returned `0` errors.

See [FINDINGS-DETAIL.md](FINDINGS-DETAIL.md) and [NEEDS-VALIDATION.md](NEEDS-VALIDATION.md) for complete evidence and reproduction details.
