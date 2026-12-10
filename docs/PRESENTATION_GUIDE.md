# LearningPal Frontend — Solo Presentation Cheat Sheet & Technical Q&A Guide

> **Tailored for YOU (100% Solo Presenter):** You built the entire frontend and you are presenting the full **10 minutes + 5-minute Q&A** solo. You own the whole clock—no handoffs, no waiting on teammates. Your goal: show live UI + source code across all 4 core ReactJS pillars and finish by **9:40** so you lock in **10/10 Time Management**.
> **How to use this guide:** Scan Section 0 and Section 8 in 10 minutes before you go on stage. Study Sections 1–7 in 1 hour to ace both the presentation and the 5-minute Q&A.
> **Rule #1:** Every code claim below was verified against the live repository. Anything marked **`[VERIFY BEFORE PRESENTING]`** depends on your local machine—check it before demo day.

---

## 0. Rules, Time Limits & Grading Rubric (Source of Truth)

### Strict 15-Minute Solo Schedule (HARD STOP at 10:00)
| Slot | Duration | What Must Happen |
|---|---|---|
| **Project Overview** | **2:00** | Title, problem, objectives, target users, major features, tech stack. No long background story. |
| **Technical Presentation & Demo** | **7:00** | Your full solo walkthrough showing **working UI + source code** across all 4 core ReactJS concepts and answering the 6 required questions below. |
| **Project Summary** | **1:00** | Wrap up overall system integration and accomplishments. Aim to finish at **9:40**. |
| **HARD CUTOFF** | **10:00** | **Stopped immediately.** Incomplete presentation at 10:00 = **0 / 10 pts** on Time Management. Opening files, switching accounts, and fixing glitches count inside the 10 minutes. |
| **Technical Q&A** | **5:00** | Solo technical defense: explain code, trace execution/state/hooks/data flow/routing/errors, or perform a **live minor code edit**. |

### The 6 Questions Your 7-Minute Walkthrough Must Answer
1. What specific features/modules did I develop? *(All frontend portals, shared UI kit, routing, state, and REST layer.)*
2. How does my implementation work?
3. What ReactJS concepts did I implement?
4. Where in the source code are these concepts implemented?
5. Why did I choose this particular implementation?
6. How do all modules integrate into one cohesive application?

### Rubric Breakdown (100 Points Total)
- **Overall Presentation (40 pts):** Project Overview (5) · Functionality (10) · System Integration (10) · Presentation Organization (5) · Time Management (10).
- **Technical & Individual Assessment (60 pts):** Individual Contribution (10) · **React Hooks (10)** · **State Management (10)** · **React Routes (10)** · **REST API Integration (10)** · Technical Defense (10).

---

## 1. The Project in 30 Seconds & 2 Minutes

### 30-Second Elevator Pitch
**LearningPal** is a multi-tenant web platform that finds student **learning gaps** at the topic level—not just final quiz scores. Students take diagnostics and quizzes with a friendly **Study Pal** companion, see exact weak topics, study teacher-provided materials, and track mastery growth. Teachers see class-wide gap charts, log interventions, draft questions with AI from uploaded PDFs/DOCX, and manage class leaderboards.

### 2-Minute Project Overview Script (Hits All 6 Required Items)
1. **Title & Description:** *LearningPal* — a role-based diagnostic learning and classroom analytics web app styled like a warm composition notebook (Paper / Chalkboard themes).
2. **Problem Addressed:** Traditional quizzes only show a raw score (e.g., 65%). Students don't know *which* sub-topics caused their errors, and teachers spend hours manually spotting who needs help across large sections.
3. **Project Objectives:**
   - Diagnose topic-level mastery (`STRENGTH` ≥80%, `DEVELOPING` 60–79%, `GAP` <60%, `INSUFFICIENT_DATA` <3 questions).
   - Close the loop with targeted study resources, teacher interventions, and retakes.
   - Support multi-institution isolation and role-based workflows in one cohesive SPA.
4. **Target Users (4 Roles):**
   - **Students (`STUDENT`)** — join classes via code, take assessments, review results/leaderboard, track mastery.
   - **Teachers (`TEACHER`)** — manage classes & subjects, upload PDF/DOCX files, draft AI questions, review/grade attempts, log interventions, run gap validation.
   - **Institution Admins (`ADMIN`)** — approve pending teachers, view validation & usability evaluation dashboards.
   - **Super Admins (`SUPER_ADMIN`)** — provision and manage institutions platform-wide.
5. **Major Features:**
   - Class join codes, timed & strict-mode assessments (MCQ, Enumeration, Essay with rubrics).
   - Delayed result release + Study Pal Top-10 podium leaderboard with short-name privacy.
   - Topic mastery bars, trend arrows, and Recharts class-wide gap analytics.
   - Teacher PDF/DOCX upload + async AI question drafting with live polling & review/approval.
   - Pedagogical intervention logging with before/after mastery outcomes.
6. **Technologies Utilized:**
   - **Frontend:** React 18, Vite 5, React Router 7, Tailwind CSS 3, Recharts, Lucide React, Framer Motion.
   - **Backend:** Java Spring Boot REST API + relational database with JWT authentication.

---

## 2. Frontend Architecture in Plain Words

### Tech Stack (`frontend/package.json`)
- **React 18 (`react`, `react-dom`)** — builds the UI from reusable components.
- **Vite 5 (`vite`)** — fast dev server and production bundler.
- **React Router 7 (`react-router-dom`)** — client-side SPA routing (`BrowserRouter`, `Routes`, `Route`, `Navigate`, `useParams`, `useSearchParams`, `useNavigate`).
- **Tailwind CSS 3 (`tailwindcss`)** — utility-first styling powered by custom notebook design tokens in `frontend/tailwind.config.js`.
- **Recharts (`recharts`)** — responsive bar charts for class topic mastery (`ClassOverviewTab.jsx`, `InteractiveDemo.jsx`).
- **Lucide React (`lucide-react`)** — crisp vector icons.
- **Framer Motion (`framer-motion`)** — hero entrance animation (`Hero.jsx`).

### Folder Structure (`frontend/src/`)
```text
frontend/src/
├── App.jsx                  # Root wrapper (Theme -> Auth -> Router -> Pal) + all 35 <Route> definitions
├── main.jsx                 # ReactDOM entry point
├── index.css                # Pure-CSS notebook paper textures, dark shadows, prefers-reduced-motion
├── context/
│   ├── AuthContext.jsx      # Global auth state (user, token, login, signup, logout, session restore)
│   └── ThemeContext.jsx     # Paper (light) vs Chalkboard (dark) mode synced to localStorage
├── services/                # REST API layer (8 files)
│   ├── api.js               # Central fetch wrapper: Bearer JWT injection, FormData, JSON error parsing, binary download
│   ├── authService.js       # /auth/login, /auth/signup, /auth/me, profile update
│   ├── studentService.js    # Classes, assessments, attempts, results, leaderboard, progress, Pal
│   ├── teacherService.js    # Classes, subjects, topics, questions, quizzes, file upload, interventions, validation
│   ├── aiService.js         # AI status, async job creation, polling, draft review/approve/reject
│   ├── adminService.js      # Pending teacher approvals, institution validation & evaluation metrics
│   ├── superAdminService.js # Multi-institution management
│   └── surveyService.js     # Usability survey submission
├── components/              # 21 shared UI building blocks (NotebookPrimitives, MasteryPrimitives, ProtectedRoute, AssessmentLeaderboard, FloatingPal, etc.)
├── pages/                   # 27 page files (26 routed + 1 legacy unused StudentHome.jsx) + 5 class-tabs/ sub-pages
├── data/content.js          # Static landing-page copy & curated InteractiveDemo mock dataset
└── utils/                   # roleHome.js (role -> home path map) & palEngine.js (Study Pal mood logic)
```

### How Pages, Components & Notebook Primitives Fit Together
- **Analogy:** Like Lego bricks. `NotebookPrimitives.jsx` provides the standard bricks (`PortalShell`, `NotebookCard`, `NotebookButton`, `Field`, `NotebookTabs`, `NotebookLoader`, `EmptyState`, `NotebookModal`). Every page assembles those same bricks, so Student, Teacher, Admin, and Super Admin portals all look and behave consistently.
- **Provider Shell (`App.jsx` lines 45–50):**
  `ThemeProvider` → `AuthProvider` → `BrowserRouter` → `PalProvider` → `<Routes>` + `<FloatingPal />`.

### How Frontend Talks to Backend
- Every REST call flows through **`apiRequest(endpoint, options)`** in `frontend/src/services/api.js`.
- Base URL: `import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'`.
- Domain services (`studentService.js`, `teacherService.js`, `aiService.js`, etc.) wrap endpoints into clean functions so React pages never hardcode URLs or headers.

### How Login, Roles, Route Protection & Expiry Work
1. **Login (`Login.jsx` → `AuthContext.jsx`):** User submits email/password → `POST /api/auth/login` returns `{ token, user }`.
2. **Where the token lives:** Saved in `localStorage` under key `learningpal_token` (`AuthContext.jsx` line 6).
3. **Session restore on refresh:** On app mount, `AuthProvider`'s `useEffect` reads `learningpal_token` and calls `GET /api/auth/me` to re-hydrate `user`. Also listens to `window` `'storage'` events so logging out in one tab logs out other tabs.
4. **Route protection (`ProtectedRoute.jsx`):**
   - While `loading` is true → renders `NotebookLoader`.
   - If not authenticated → `<Navigate to="/login" replace />`.
   - If authenticated with wrong role → `<Navigate to={getRoleHome(user.role)} replace />` (`STUDENT`→`/student`, `TEACHER`→`/teacher`, `ADMIN`→`/admin`, `SUPER_ADMIN`→`/super`).
5. **What happens on token expiry (401):**
   - `api.js` line 51–54 catches HTTP `401` and deletes `learningpal_token` from `localStorage`, then throws an Error with `error.status = 401`.
   - Individual pages catch `err.status === 401`, call `logout()`, and `navigate('/login', { replace: true })` (e.g., `TeacherSubjectDetail.jsx` line 198, `TakeAssessment.jsx` line 200).
   - **Honest note:** Backend always enforces authorization too; frontend guards are for UX and clean routing, never the only security layer.

### How State Is Handled (3 Tiers)
1. **Global App State (React Context — 3 Providers):**
   - `AuthContext` (`user`, `token`, `loading`, `isAuthenticated`).
   - `ThemeContext` (`darkMode`, `toggleDarkMode`).
   - `PalContext` inside `FloatingPal.jsx` (current Study Pal mood/speech bubble via `usePalMoment`).
2. **URL State (`useParams`, `useSearchParams`):**
   - Active class/subject/attempt IDs live in route params (`/teacher/classes/:id`).
   - Active tabs and filters live in query strings (`?tab=students&filter=gap` in `TeacherClassDetail.jsx`, `?demo=teacher` in `InteractiveDemo.jsx`) so refresh and back-button preserve view state.
3. **Local Component State (`useState`, `useRef`, `useMemo`):**
   - Page data, modal open/close flags, form inputs, loading/error banners, and refs for timers/double-submit guards (`submittingRef` in `TakeAssessment.jsx`).

---

## 3. File Map ("Show Me Where" Live Reference)

### Quick Jump by the 4 Core Rubric Topics
| Rubric Topic | Best File to Open Live | Exact Symbol & Lines |
|---|---|---|
| **React Hooks** | `frontend/src/pages/TeacherSubjectDetail.jsx` | `useEffect` (initial `Promise.all` load L177–215; AI job polling L218–237) |
| **React Hooks** | `frontend/src/pages/TakeAssessment.jsx` | `useCallback` (`handleSubmit`), `useEffect` (countdown timer L221–240 & strict-mode listeners L243–270), `useRef` (`submittingRef`) |
| **React Hooks** | `frontend/src/components/FloatingPal.jsx` | Custom hook `usePalMoment` (L39–53) with cleanup on unmount |
| **State Management** | `frontend/src/context/AuthContext.jsx` | `AuthProvider` & `useAuth` (L26–175) |
| **State Management** | `frontend/src/context/ThemeContext.jsx` | `ThemeProvider` & `useTheme` (L11–41) |
| **State Management** | `frontend/src/pages/TeacherClassDetail.jsx` | URL-synced tab state via `useSearchParams` (L49–53) + local state for 5 tabs |
| **React Routing** | `frontend/src/App.jsx` | All 35 `<Route>` definitions + provider hierarchy (L43–327) |
| **React Routing** | `frontend/src/components/ProtectedRoute.jsx` | Role guard + `<Navigate replace />` (L14–39) |
| **React Routing** | `frontend/src/utils/roleHome.js` | `ROLE_HOME_MAP` & `getRoleHome()` (L1–13) |
| **REST API Integration** | `frontend/src/services/api.js` | `apiRequest()` (L17–65) & `apiDownload()` (L74–115) |
| **REST API Integration** | `frontend/src/services/aiService.js` | `AI_QUESTION_RULES` + async job/draft endpoints (L6–120) |
| **REST API Integration** | `frontend/src/services/teacherService.js` | Multipart `FormData` upload (L450–455) |

### Feature-to-File Map
| Feature | File Path | Key Component / Function |
|---|---|---|
| Landing page + mock demo | `frontend/src/pages/LandingPage.jsx`, `frontend/src/components/InteractiveDemo.jsx` | `InteractiveDemo`, `demoContent` (`frontend/src/data/content.js`) |
| Login & Signup validation | `frontend/src/pages/Login.jsx`, `frontend/src/pages/Signup.jsx` | `handleSubmit`, `validate()`, `PASSWORD_REGEX` |
| Shared Notebook UI kit | `frontend/src/components/NotebookPrimitives.jsx` | `NotebookButton`/`Button`, `Field`, `NotebookCard`, `PortalShell`, `NotebookLoader`, `EmptyState`, `NotebookTabs` |
| Mastery badges & bars | `frontend/src/components/MasteryPrimitives.jsx` | `MASTERY_CONFIG`, `StatusBadge`, `TrendIndicator`, `MasteryBar` |
| Student class workspace | `frontend/src/pages/StudentSubjectsHome.jsx`, `frontend/src/pages/SubjectDashboard.jsx` | Join class modal, assessments list, study resources |
| Taking a quiz (timer/strict) | `frontend/src/pages/TakeAssessment.jsx` | Countdown timer, strict-mode tab/fullscreen tracking, submit guard |
| Quiz result & leaderboard | `frontend/src/pages/AttemptResult.jsx`, `frontend/src/components/AssessmentLeaderboard.jsx` | Delayed release state, `PODIUM_TIERS`, `AssessmentLeaderboard` |
| Student mastery progress | `frontend/src/pages/StudentProgress.jsx`, `frontend/src/pages/TopicProgressDetail.jsx` | Topic cards, mistake drill-down, feedback rating |
| Teacher class cockpit | `frontend/src/pages/TeacherClassDetail.jsx` + `frontend/src/pages/class-tabs/*.jsx` | 5 modular tabs: Overview (Recharts), Students, Assessments, Interventions, Ratings |
| Teacher submissions & release | `frontend/src/pages/TeacherAssessmentSubmissions.jsx`, `frontend/src/pages/TeacherAttemptReview.jsx` | Delayed release toggle, leaderboard preview, grade override |
| File upload + AI drafting | `frontend/src/pages/TeacherSubjectDetail.jsx`, `frontend/src/services/aiService.js` | `FormData` upload (L935), `setInterval` polling (L218–237), draft review modal |
| Teacher/Admin gap validation | `frontend/src/pages/TeacherValidationHub.jsx`, `TeacherValidationLabeling.jsx`, `TeacherValidationReport.jsx`, `AdminValidationReport.jsx` | `ValidationReportView.jsx` |
| Admin & Super Admin | `frontend/src/pages/AdminHome.jsx`, `AdminEvaluationDashboard.jsx`, `SuperAdminDashboard.jsx` | Teacher approval, SUS survey metrics, institution CRUD |
| Design tokens & CSS | `frontend/tailwind.config.js`, `frontend/src/index.css` | `paper`, `ink`, `redpen`, `highlighter`, `chalkboard`, `.bg-ruled-paper`, `prefers-reduced-motion` |

---

## 4. Key Concepts (Analogy First → Real Code)

1. **Component Reuse**
   - *Analogy:* A rubber stamp—carve it once, stamp it cleanly across 26 pages.
   - *Code:* `NotebookButton`, `NotebookCard`, `Field`, `PortalShell` in `frontend/src/components/NotebookPrimitives.jsx`. `StatusBadge` and `MasteryBar` in `frontend/src/components/MasteryPrimitives.jsx`.
2. **Props & State**
   - *Analogy:* **Props** are ingredients handed into a kitchen (read-only); **State** is the kitchen's live notepad (changes over time and triggers a re-render).
   - *Code:* `TeacherClassDetail.jsx` holds fetched `overview`, `roster`, `classInterventions` in `useState` and passes them as props to `ClassOverviewTab.jsx` (L84–90).
3. **React Hooks (`useState`, `useEffect`, `useContext`, `useCallback`, `useMemo`, `useRef`, Custom Hooks)**
   - *Analogy:* Hooks are power outlets that let plain function components plug into React's memory (`useState`), side effects (`useEffect`), shared wiring (`useContext`), and non-rendering sticky notes (`useRef`).
   - *Code:* `useEffect` with cleanup in `AuthContext.jsx` (L32–80, `isMounted` + `removeEventListener`); `useCallback` in `AuthContext.jsx` (L85–152) and `TakeAssessment.jsx` (`handleSubmit`); `useMemo` in `InteractiveDemo.jsx` & `ClassOverviewTab.jsx`; custom hook `usePalMoment` in `FloatingPal.jsx` (L39–53).
4. **Routing & Role Guards**
   - *Analogy:* A school building with a front desk (`BrowserRouter`) and room badge scanners (`ProtectedRoute`) that check your ID before opening the door.
   - *Code:* `App.jsx` (35 routes), `ProtectedRoute.jsx` (checks `loading`, `isAuthenticated`, `allowedRole`), `roleHome.js` (maps role to home route).
5. **Forms & Validation**
   - *Analogy:* A bouncer checking your ticket at the door (client validation for instant feedback) before the manager checks the guest list (backend validation for security).
   - *Code:* Controlled inputs (`value` + `onChange`) in `Login.jsx` (L14–55) and `Signup.jsx` (L63–91: `PASSWORD_REGEX`, email regex, confirm-password match, inline `Field` error + `aria-invalid`).
6. **Central API Layer**
   - *Analogy:* A single mailroom that stamps every outgoing envelope with your ID badge (`Authorization: Bearer <token>`) and translates every error reply into one format.
   - *Code:* `apiRequest()` and `apiDownload()` in `frontend/src/services/api.js`, called by 7 domain service files.
7. **Loading, Empty & Error States**
   - *Analogy:* A good restaurant tells you when food is cooking (loading), when the menu item is sold out (empty), and when the kitchen had an issue with a "Try Again" button (error).
   - *Code:* `NotebookLoader`, `EmptyState`, and `role="alert"` error banners with retry button (see `AssessmentLeaderboard.jsx` L90–114).
8. **Responsive Design**
   - *Analogy:* Water filling whatever container it's poured into—cards stack on phones and expand into multi-column grids on laptops.
   - *Code:* Tailwind responsive prefixes (`sm:`, `md:`, `lg:`) across pages, `ResponsiveContainer` from Recharts in `ClassOverviewTab.jsx`, mobile-friendly `min-h-[44px]` touch targets in `NotebookPrimitives.jsx` (L25, L116).
9. **Accessibility (A11y)**
   - *Analogy:* Building ramps and clear signs, not just stairs.
   - *Code:*
     - **Keyboard focus:** `focus-visible:ring-2 focus-visible:ring-redpen` (`NotebookPrimitives.jsx` L50), skip link (`Login.jsx` L59–64).
     - **Contrast:** Ink `#1B2534` on cream paper `#FDFBF7` (~13.8:1 documented in `tailwind.config.js` L22).
     - **Reduced motion:** `@media (prefers-reduced-motion: reduce)` in `index.css` (L19–40) + `motion-reduce:transition-none` in `MasteryPrimitives.jsx` (L132).
     - **Never color alone:** `StatusBadge` pairs color + icon + text label (`MasteryPrimitives.jsx` L46–66); `MasteryBar` sets `role="progressbar"` + `aria-valuenow` (L125–129).
10. **Design Tokens & Notebook Theme**
    - *Analogy:* A shared paint swatch book so nobody invents random hex codes.
    - *Code:* `frontend/tailwind.config.js` (`paper`, `ink`, `redpen`, `highlighter`, `chalkboard`, `shadow-notebook*`), `frontend/src/index.css` (pure-CSS `.bg-ruled-paper`, `.bg-graph-paper`, `.bg-dot-paper` — zero external texture images), `ThemeContext.jsx` toggles `.dark` class on `<html>`.
11. **Safe Rendering (XSS Defense)**
    - *Analogy:* Treating user text as ink printed inside a glass frame, never as live instructions the browser executes.
    - *Code:* **Zero** uses of `dangerouslySetInnerHTML` anywhere in `frontend/src/`. Even formatted code snippets in `AttemptResult.jsx` (`renderFormattedText`, L38–75) render safely as JSX `<pre><code>{part}</code></pre>` so React auto-escapes HTML.
12. **Polling (AI Drafting Progress) & Timed Intervals**
    - *Analogy:* Checking the oven window every 2 seconds until the timer dings, then turning off the alarm when you leave the kitchen.
    - *Code:* `TeacherSubjectDetail.jsx` (L218–237): `useEffect` starts a `setInterval(..., 2000)` calling `aiService.getJob(activeAiJob.id)` while job status is not `COMPLETED`/`FAILED`/`CANCELLED`, and cleans up with `return () => clearInterval(timer)`. `TakeAssessment.jsx` (L221–240) uses a 1-second `setInterval` anchored to server `startedAt` to prevent client clock drift.
13. **File Upload UI**
    - *Analogy:* Shipping a physical binder in a special parcel box (`FormData`) instead of typing it into a JSON postcard.
    - *Code:* `TeacherSubjectDetail.jsx` (L920–961) validates PDF/DOCX client-side, builds `new FormData()`, appends `file`, `title`, `description`, `topicId`, and calls `teacherService.uploadFile()`. `api.js` (L30) skips setting `Content-Type` when `body instanceof FormData` so the browser automatically sets `multipart/form-data` with the correct boundary.

---

## 5. 10-Minute Presentation & Demo Runbook

> **Prep BEFORE walking up (`[VERIFY BEFORE PRESENTING]`):**
> 1. Confirm backend (`http://localhost:8080`) and frontend (`npm run dev`, usually `http://localhost:5173`) are running.
> 2. Confirm demo data is seeded (`app.seed.demo.enabled=true` in local `application.properties`) and know your local `app.seed.demo.password` (never hardcode/share real secrets).
> 3. Pre-open 3 browser profiles or tabs (or have demo emails ready to paste) AND pre-open VS Code tabs: `App.jsx`, `ProtectedRoute.jsx`, `AuthContext.jsx`, `api.js`, `TeacherClassDetail.jsx`, `TeacherSubjectDetail.jsx`, `TakeAssessment.jsx`, `AssessmentLeaderboard.jsx`.

### Demo Accounts (from `docs/DEMO_GUIDE.md`)
| Role | Email | Key Data to Show |
|---|---|---|
| **Student (Showcase)** | `showcase@demo.learningpal.local` | Alex Rivera — Section A (`PILOT1`), Loops gap→improving, teacher grade override, intervention outcome |
| **Teacher** | `teacher.pilot1@demo.learningpal.local` | Dr. Alan Turing — Section A (`PILOT1`), 18 students, Recharts gap chart, interventions, AI drafting |
| **Admin** | `admin.pilot@demo.learningpal.local` | Pilot University — Pending teacher (Mr. Claude Shannon), validation & evaluation dashboards |
| **Super Admin** | `superadmin@learningpal.edu` | Platform-wide institution management |

### Timed Script (Strict 10:00 Budget — Leave 30s Buffer!)

#### Minute 0:00 – 2:00 | Project Overview (2 min)
- **Screen:** Landing Page (`/`) — briefly toggle Paper/Chalkboard mode, scroll to `InteractiveDemo` (mention it's a curated preview; real data is inside the portals).
- **Say:** Deliver Section 1's 6 points (Title, Problem, Objectives, 4 Roles, Features, React/Vite/Tailwind/Spring Boot stack). Stop at **1:55**.

#### Minute 2:00 – 8:50 | Solo Technical Presentation & Code Walkthrough (6m50s across 4 Beats)
> **Pro tip for solo speed:** Pre-log in **Student** in Chrome Profile 1 and **Teacher** in Chrome Profile 2 (or an Incognito window) so you don't waste 30 seconds typing passwords on stage. Keep a phone timer running in front of you.

- **Beat 1 (2:00 – 3:45) | Auth, Routing & Student Mastery Loop — *Routing + Global State*:**
  - *Click (45s):* Show Student (`showcase@demo.learningpal.local`) on `/student` → open **Section A** → open **Progress** (show Loops *Improving* `StatusBadge` + `MasteryBar`) → open an Attempt Result showing teacher grade override + `AssessmentLeaderboard` Study Pal podium.
  - *Open VS Code (60s):* `App.jsx` (L45–50 provider stack, 35 `<Route>`s) → `ProtectedRoute.jsx` (L14–39 role check + `<Navigate replace />`) → `AuthContext.jsx` (L26–80 `useEffect` session restore via `/api/auth/me` + cross-tab `storage` listener).
  - *Say:* "I built all 4 role portals in one SPA. `ProtectedRoute` reads `useAuth()` and routes each role via `roleHome.js`. Global state stays lean with 3 Contexts—`Theme`, `Auth`, and `Pal`—instead of heavy Redux boilerplate."

- **Beat 2 (3:45 – 5:25) | Assessment Timer, Strict Mode & Study Pal — *React Hooks*:**
  - *Click (25s):* Briefly open an assessment or highlight the Floating Study Pal in the corner.
  - *Open VS Code (75s):* `TakeAssessment.jsx` (L221–240 server-anchored 1-sec countdown `useEffect` with `clearInterval`, `useCallback` on `handleSubmit`, `useRef` `submittingRef` blocking double-submit) → `FloatingPal.jsx` (L39–53 custom hook `usePalMoment` with unmount cleanup).
  - *Say:* "For **React Hooks**, I used `useEffect` with cleanup to prevent timer leaks, `useCallback` to keep `handleSubmit` stable across renders, `useRef` for synchronous double-submit guards without extra re-renders, and custom hooks like `usePalMoment`."

- **Beat 3 (5:25 – 7:10) | Teacher Class Cockpit & Analytics — *URL State + Props + Recharts*:**
  - *Click (45s):* Switch to Teacher window (`teacher.pilot1@demo.learningpal.local`) → open **Section A** → show **Overview** Recharts topic gap bar chart → click **Students** tab (point out `?tab=students` in the URL) → click **Interventions** tab (show Improved/Waiting outcomes).
  - *Open VS Code (60s):* `TeacherClassDetail.jsx` (L49–53 `useSearchParams` tab state + `Promise.all` load) → `ClassOverviewTab.jsx` (Recharts `BarChart` + `useMemo` + custom tooltip).
  - *Say:* "Instead of burying tab state in `useState`, I synced it to the URL with `useSearchParams` so refresh and the browser Back button preserve your exact tab, and split the cockpit into 5 clean subcomponents under `pages/class-tabs/`."

- **Beat 4 (7:10 – 8:50) | REST API Layer, File Upload & AI Polling — *REST API Integration*:**
  - *Click (30s):* Open a Teacher Subject → show uploaded PDF/DOCX resources and AI drafting status (and mention Admin approval at `/admin` for `admin.pilot@demo.learningpal.local`).
  - *Open VS Code (70s):* `api.js` (L17–65 `apiRequest`: Bearer JWT injection, `FormData` `Content-Type` skip on L30, standardized `{ message }` error parsing, `401` token wipe) → `TeacherSubjectDetail.jsx` (L920–961 `FormData` upload + L218–237 2-second `setInterval` AI polling with cleanup).
  - *Say:* "All 7 domain services route through one `api.js` client—native `fetch` with zero Axios overhead—handling JSON, `FormData` uploads, binary downloads (`apiDownload`), and unified error banners."

#### Minute 8:50 – 9:40 | Project Summary (50 sec — finish 20s early!)
- **Screen:** Return to the Teacher Overview or Landing Page (or 1 summary slide) showing the full loop: *Student takes diagnostic → REST API grades & detects topic gaps → Teacher sees Recharts gap radar & logs intervention → Student studies & improves.*
- **Say:** "Every role—Student, Teacher, Admin, and Super Admin—integrates through one React Router tree, one `AuthContext`, one `api.js` client, and one accessible `NotebookPrimitives` design system. Thank you—I'm ready for your questions."

### What Could Go Wrong & Backup Plan
| Failure | Instant Backup (Do NOT Panic or Burn >15s) |
|---|---|
| Backend is down / 500 error | Show the clean error banner in the UI as proof of `api.js` error handling, then switch immediately to VS Code + Landing Page `InteractiveDemo` (`/`) to continue explaining code. |
| AI local LLM (`qwen/qwen3-14b`) is offline | Expected on laptops without GPU! Explain `aiStatus.available` gracefully disables the button (`TeacherSubjectDetail.jsx` L158, L188) and walk through the polling + review code directly. |
| Forgot demo password / wrong account | Keep a local sticky note (not in git) with the demo emails and your local `app.seed.demo.password`. |
| Running short on time at 8:30 | Skip extra clicks, show the code file immediately, and jump to the 30-second summary at 9:15 so you **never** hit the 10:00 cutoff (10/10 Time Management!). |

---

## 6. Technical Q&A Bank (5-Minute Defense)

### A. React Hooks (10 pts)
**Q1: Explain `useEffect` and its dependency array in your code.**
- *Analogy:* A security camera with a trigger list—it only re-runs when something on the list changes.
- *Answer:* `[]` runs once on mount (e.g., `AuthContext.jsx` L32–80 restores the JWT session). `[subjectId]` re-runs whenever the route param changes (`TeacherSubjectDetail.jsx` L213–215). Always return a cleanup function (`clearInterval`, `removeEventListener`) to prevent memory leaks.
- *Proof:* `frontend/src/context/AuthContext.jsx` (L32–80), `frontend/src/pages/TeacherSubjectDetail.jsx` (L218–237).

**Q2: What happens if you forget a dependency or forget cleanup in `useEffect`?**
- *Answer:* Missing a dependency causes **stale closures** (the effect reads old state). Missing cleanup leaves old timers or listeners running after unmount, causing duplicate API calls or memory leaks. That's why our polling `useEffect` returns `() => clearInterval(timer)`.
- *Proof:* `frontend/src/pages/TeacherSubjectDetail.jsx` (L236), `frontend/src/pages/TakeAssessment.jsx` (L239).

**Q3: Why did you use `useRef` instead of `useState` in `TakeAssessment.jsx`?**
- *Analogy:* `useState` rings a bell to redraw the screen; `useRef` is a quiet sticky note that updates instantly without redrawing.
- *Answer:* We use `submittingRef` and `autoSubmittedRef` to block double-submissions synchronously when the countdown hits zero. Updating a ref doesn't wait for a re-render and doesn't trigger extra renders.
- *Proof:* `frontend/src/pages/TakeAssessment.jsx` (L213, L231–234).

**Q4: Why did you use `useCallback` and `useMemo`?**
- *Answer:* `useCallback` keeps function references stable across renders (e.g., `login`/`logout` in `AuthContext.jsx`, `handleSubmit` in `TakeAssessment.jsx` so the timer `useEffect` doesn't reset every render). `useMemo` caches derived data like chart series or filtered lists (`ClassOverviewTab.jsx`, `InteractiveDemo.jsx`).
- *Proof:* `frontend/src/context/AuthContext.jsx` (L85–152), `frontend/src/pages/TakeAssessment.jsx` (L217).

**Q5: Did you write any custom hooks?**
- *Answer:* Yes—three: `useAuth()` (`AuthContext.jsx` L169), `useTheme()` (`ThemeContext.jsx` L39), and `usePalMoment(moment)` (`FloatingPal.jsx` L39–53), which registers a page's Study Pal mood and automatically clears it when the page unmounts.

### B. State Management & Component Rendering (10 pts)
**Q6: Trace what happens when a user clicks Login and state changes.**
- *Answer:* `Login.jsx` calls `login()` in `AuthContext` → `authService.login()` sends `POST /api/auth/login` → on success, `localStorage.setItem('learningpal_token', token)` + `setToken()` + `setUser()` run → React re-renders `AuthContext.Provider` and every consumer using `useAuth()` → `navigate(getRoleHome(role), { replace: true })` opens the user's portal.
- *Proof:* `frontend/src/pages/Login.jsx` (L31–55), `frontend/src/context/AuthContext.jsx` (L85–93).

**Q7: Why Context API instead of Redux or Zustand?**
- *Analogy:* You don't rent a moving truck to carry three groceries.
- *Answer:* Our truly global state is tiny and changes rarely: auth session, dark/light theme, and the floating Pal bubble. Everything else is page-scoped server data or URL params. Context avoids Redux boilerplate while staying easy to trace. *Trade-off:* If we later need cross-page caching or background refetching, we'd add TanStack Query (React Query).
- *Proof:* `frontend/src/App.jsx` (L45–48).

**Q8: Why store active tabs in URL search params (`?tab=students`) instead of `useState`?**
- *Answer:* Putting tab state in `useSearchParams` (`TeacherClassDetail.jsx` L49–53) makes tabs bookmarkable, shareable, and preserved when the user refreshes or clicks the browser Back button from a student detail page.

### C. React Routing & Navigation (10 pts)
**Q9: How does `ProtectedRoute` stop a Student from opening `/teacher` or `/admin`?**
- *Answer:* `ProtectedRoute` reads `{ user, isAuthenticated, loading }` from `useAuth()`. If unauthenticated, it renders `<Navigate to="/login" replace />`. If logged in with a role not in `allowedRole`, it redirects to `getRoleHome(user.role)` (`/student`). `replace` prevents broken Back-button loops.
- *Proof:* `frontend/src/components/ProtectedRoute.jsx` (L14–39).

**Q10: Why does `App.jsx` have both `/student/classes/:classId/...` and `/student/subjects/:subjectId/...` routes?**
- *Answer:* The app evolved from subject-scoped views to class-section-scoped views. Keeping the subject-scoped and legacy routes pointing to the same components (`SubjectDashboard`, `TakeAssessment`, `AttemptResult`) preserves backward compatibility while new navigation uses class-scoped paths.
- *Proof:* `frontend/src/App.jsx` (L65–180).

**Q11: What happens if someone types an invalid URL like `/does-not-exist`?**
- *Answer:* The wildcard catch-all `<Route path="*" element={<NotFound />} />` at the bottom of `App.jsx` (L319) renders a friendly notebook 404 page instead of a blank screen.

### D. REST API Integration & Error Handling (10 pts)
**Q12: Trace the full data flow from a React button click to the backend and back.**
- *Answer:* Example—Teacher uploads a PDF:
  1. Form submit in `TeacherSubjectDetail.jsx` (L920) validates file type and builds `FormData`.
  2. Calls `teacherService.uploadFile(subjectId, formData)` (`teacherService.js` L450).
  3. `apiRequest()` (`api.js` L17) attaches `Authorization: Bearer <jwt>`, omits `Content-Type` for `FormData`, and runs `fetch()`.
  4. Backend extracts text and returns JSON → `apiRequest` parses JSON → `setFiles(prev => [created, ...prev])` updates UI and shows a toast.

**Q13: How are API errors and network failures handled?**
- *Answer:* In `api.js` (L40–62): (1) If `fetch` throws (offline/server down), we throw a friendly connection error. (2) If `!response.ok`, we read the backend's standardized `{ message }` JSON, attach `error.status` and `error.data`, wipe `learningpal_token` on `401`, and throw. (3) Pages catch it and show an inline `role="alert"` banner with retry—never a silent failure or white screen.
- *Proof:* `frontend/src/services/api.js` (L35–63).

**Q14: Why native `fetch` in `api.js` instead of Axios?**
- *Answer:* Native `fetch` is built into every browser (zero extra bundle weight) and our thin 116-line `api.js` wrapper gives us everything we needed: base URL, JWT header injection, `FormData` handling, unified error parsing, and `apiDownload()` for binary file blobs. *Trade-off:* Axios gives built-in interceptors and request cancellation helpers out of the box.

### E. Live Minor Code Modification Recipes (Evaluator Task #8!)
If the professor says *"Change something small in the code and show me it works,"* stay calm and know these instant 1-line edits (Vite HMR updates the browser in <1 second):
- **Change a Mastery threshold label or pill text:** `frontend/src/components/MasteryPrimitives.jsx` L14 (`label: 'Strength'` → `'Mastered'`).
- **Change a button color/variant:** Pass `variant="mint"` or `variant="yellow"` to any `<NotebookButton>` (`NotebookPrimitives.jsx` L8–21).
- **Change the AI polling interval:** `frontend/src/pages/TeacherSubjectDetail.jsx` L235 (`2000` → `3000`).
- **Change the Login heading or add a quick helper note:** `frontend/src/pages/Login.jsx` L87.
- **Change the default Study Pal name on Signup:** `frontend/src/pages/Signup.jsx` L30 (`palName: 'Pip'`).
- **Tip:** After demonstrating the edit, hit `Ctrl+Z` and save so your codebase stays clean!

### F. Data Flow & HTTP Status Q&A (2–4 Lines Each)
**Q15: What happens when you click Submit on a quiz?**
- *Answer:* `TakeAssessment.jsx` locks `submittingRef.current = true`, converts `answers` state into `{ questionId, selectedChoiceId?, textAnswer? }[]`, and calls `studentService.submitAttempt()` → `POST /api/student/attempts/{id}/submit`. The backend grades + updates topic mastery, and the frontend clears `lp_attempt_draft_*` from `localStorage` and navigates to `/result` with `{ replace: true }`.
- *Open:* `frontend/src/pages/TakeAssessment.jsx` (L165–218).

**Q16: How does the frontend know who the user is after a page refresh?**
- *Answer:* On app mount, `AuthProvider`'s `useEffect` reads `learningpal_token` from `localStorage` and calls `authService.me()` (`GET /api/auth/me`). While waiting, `ProtectedRoute` shows `NotebookLoader`; once `UserDto` returns, `setUser()` populates `AuthContext` and unlocks the route.
- *Open:* `frontend/src/context/AuthContext.jsx` (L32–61).

**Q17: Where is the auth token stored and where is it sent?**
- *Answer:* It is stored in `localStorage` under `learningpal_token` (`AuthContext.jsx` L6). `apiRequest()` and `apiDownload()` in `api.js` (L21–25, L76–80) read it on every call and attach `Authorization: Bearer <token>` in the HTTP headers.
- *Open:* `frontend/src/services/api.js` (L17–28).

**Q18: What happens when the token expires mid-session?**
- *Answer:* The backend returns HTTP `401`. `apiRequest()` catches `401` and deletes `learningpal_token` from `localStorage` (L51–54), then throws an error with `error.status = 401`. Most pages catch `401`, call `logout()`, and `navigate('/login', { replace: true })`.
- *Open:* `frontend/src/services/api.js` (L50–62).

**Q19: How do you stop a Student from opening a Teacher page?**
- *Answer:* Two layers: in the UI, `ProtectedRoute` (`allowedRole="TEACHER"`) sees `user.role === 'STUDENT'` and redirects to `/student` (`getRoleHome`). On the backend, Spring Security + tenant checks reject any student token calling `/api/teacher/**` with `403`/`404`.
- *Open:* `frontend/src/components/ProtectedRoute.jsx` (L30–36).

**Q20: How does the Topic Mastery progress bar update after a quiz or grade override?**
- *Answer:* We do not compute mastery math on the client. `GradingService` + `GapAnalysisService` recalculate `StudentTopicMastery` on the backend during `submitAttempt` or `gradeAnswer`, and the next `GET .../progress` returns fresh `{ percent, status, trend }` fields that `MasteryBar` and `StatusBadge` render directly.
- *Open:* `frontend/src/components/MasteryPrimitives.jsx` (L46–138).

**Q21: What does the frontend do on a `404` or `429`?**
- *Answer:* `apiRequest()` reads `{ message }` from `GlobalExceptionHandler` and throws `error` with `error.status` (`404` or `429`). Pages show an inline `role="alert"` message—e.g. `TeacherClassDetail` shows "Class not found" on `404` (which also hides cross-tenant IDs), and `StudentSubjectsHome` shows the rate-limit message on `429` after too many failed join codes.
- *Open:* `frontend/src/services/api.js` (L56–61), `backend/.../exception/GlobalExceptionHandler.java` (L79–90).

**Q22: How does the AI question drafting screen know when a background job finishes?**
- *Answer:* `POST .../ai/generate` returns an `AiGenerationJobDto` immediately. `TeacherSubjectDetail.jsx` runs a `useEffect` `setInterval` every `2000ms` calling `aiService.getJob(id)` until status hits `COMPLETED`, `FAILED`, or `CANCELLED`, then clears the interval and opens the draft review modal.
- *Open:* `frontend/src/pages/TeacherSubjectDetail.jsx` (L218–237).

**Q23: How does the Landing Page interactive demo work without a backend?**
- *Answer:* `InteractiveDemo.jsx` reads static data from `frontend/src/data/content.js` and stores the selected role, subject, and sub-tab in URL query params (`?demo=`, `?demoSubject=`, `?demoTab=`) via `useSearchParams`—zero API calls.
- *Open:* `frontend/src/components/InteractiveDemo.jsx` (L74–120).

---

## 7. Tough Questions (Weak Spots — Never Bluff!)

**1. "Where are your frontend automated tests?"**
- *Honest Answer:* We have **29 backend JUnit test files (287 `@Test` methods)** covering grading, gap analysis, leaderboards, and tenant isolation, but **0 automated frontend tests** (`frontend/package.json` has no Vitest/Testing Library setup yet). We relied on manual browser testing and structured UX/parity audits.
- *What we'd do next:* Add Vitest + React Testing Library for critical flows first (`ProtectedRoute`, `AuthContext`, `Login`/`Signup` validation, `TakeAssessment` timer/submit).

**2. "Isn't storing the JWT in `localStorage` vulnerable to XSS?"**
- *Honest Answer:* Yes—we even documented this in a comment at `AuthContext.jsx` line 5. Any injected JavaScript could read `localStorage`. We mitigate XSS today by having **zero `dangerouslySetInnerHTML`** uses in the frontend so React escapes all rendered text.
- *What we'd do next:* Move JWTs to `HttpOnly; Secure; SameSite=Strict` cookies behind a reverse proxy, plus add refresh-token rotation (currently 401 simply wipes the token in `api.js` L51–54).

**3. "Why is `TeacherSubjectDetail.jsx` over 4,200 lines long?"**
- *Honest Answer:* It grew into a single hub holding topics, question bank, quizzes, resources, file uploads, and AI drafting modals (4,277 lines). By contrast, we already refactored `TeacherClassDetail.jsx` into 5 clean tab modules under `pages/class-tabs/`.
- *What we'd do next:* Split `TeacherSubjectDetail.jsx` the same way—into `subject-tabs/` (`TopicsTab`, `QuestionsTab`, `QuizzesTab`, `FilesAndAiTab`)—and delete the unused legacy `StudentHome.jsx`.

**4. "Is the interactive demo on the landing page using real backend data?"**
- *Honest Answer:* No—`InteractiveDemo.jsx` intentionally uses curated static data from `frontend/src/data/content.js` so visitors can explore both Student and Teacher workflows without logging in or hitting the database. All authenticated portals (`/student`, `/teacher`, `/admin`, `/super`) use live Spring Boot REST APIs.

**5. "How is your bundle performance? Do you do code-splitting?"**
- *Honest Answer:* Right now `App.jsx` imports all 26 routed pages eagerly—we do not use `React.lazy()` / `Suspense` yet. For a classroom SPA this is still fast locally, and Vite minifies + tree-shakes the production build (`npm run build`), `[VERIFY BEFORE PRESENTING]` actual bundle size.
- *What we'd do next:* Lazy-load role portals (`Teacher*`, `Admin*`, `SuperAdmin*`) with `React.lazy` so a Student never downloads Admin/Teacher chart code.

**6. "What happens if a user's token expires mid-session? Does `api.js` redirect them automatically?"**
- *Honest Answer:* `api.js` removes `learningpal_token` on `401` and throws `error.status = 401`, relying on each page's `catch` block to call `logout()` and `navigate('/login')`. That works on our main pages, but it is repetitive and easy to miss on a new page.
- *What I'd do next:* Dispatch a custom `auth:expired` event from `api.js` that `AuthProvider` listens to once globally.

**7. "You built this solo—how do I know you understand every part and didn't just copy-paste it?"**
- *Confident Answer:* *"Feel free to pick any route, hook, or API call—I can trace the state flow, explain why I chose that pattern, and make a live edit right now."* Your fluency across `App.jsx`, `AuthContext.jsx`, `api.js`, `TakeAssessment.jsx`, and `TeacherSubjectDetail.jsx` is the best proof.

---

## 8. One-Page "Last Minute" Summary

### Top 10 Things to Remember on Stage
1. **Hard stop at 10:00** — incomplete presentation = **0/10** Time Management. Pace your 4 beats (`2:00` → `3:45` → `5:25` → `7:10` → `8:50`) and finish by **9:40**.
2. **Pre-open Student + Teacher in 2 browser windows** and keep your 6 key VS Code tabs open so zero seconds are lost switching logins or hunting files.
3. **4 Core ReactJS Pillars:** Hooks (`useState`/`useEffect`/`useContext`/`useCallback`/`useMemo`/`useRef`), State (3 Contexts + URL + Local), Routing (35 routes + `ProtectedRoute`), REST API (`api.js` + 7 services).
4. **3 Context Providers** wrap `App.jsx`: `ThemeProvider` → `AuthProvider` → `BrowserRouter` → `PalProvider`.
5. **JWT lives in `localStorage`** (`learningpal_token`), attached by `api.js` as `Authorization: Bearer <token>`, restored via `/api/auth/me` on mount.
6. **File uploads use `FormData`** — `api.js` intentionally omits `Content-Type` so the browser sets the multipart boundary.
7. **AI drafting uses 2-second polling** (`setInterval` in `TeacherSubjectDetail.jsx` L218–237) with `clearInterval` cleanup.
8. **Zero `dangerouslySetInnerHTML`** in the entire frontend (React auto-escapes JSX).
9. **Accessible by design:** `StatusBadge` never uses color alone (color + icon + text), `prefers-reduced-motion` is respected, and dark Chalkboard mode uses high-contrast tokens.
10. **Never bluff in Q&A:** Admit limits honestly (0 frontend tests, `localStorage` JWT, large `TeacherSubjectDetail.jsx`) and state the exact next step.

> **One-Line Data Flow Cheat:** `Page/Form` → `Service` (`*Service.js`) → `apiRequest()` (`api.js`, attaches Bearer JWT) → `Spring Controller` → `Service` → `DTO / { message }` → `useState` / `Context` → `NotebookPrimitives` UI.

---

## 9. Complete Data Flow Reference (Plumbing, Index & Flagship Diagrams)

> **Guide Organization Note:** To keep this guide scannable in 10 minutes, the **complete feature-by-feature call chains** for all 26 routed pages and sub-features live in [DATA_FLOW.md](DATA_FLOW.md). Below is the cross-cutting plumbing, the quick Feature Index, a 60-second explanation script, and the 4 flagship sequence diagrams.

### How to Explain Data Flow in 60 Seconds
> *"In LearningPal, data flows in one predictable loop. A React page never calls `fetch` directly—it calls a domain service like `studentService.js` or `teacherService.js`, which routes through `apiRequest()` in `api.js`. `apiRequest` attaches the JWT from `localStorage` as a Bearer header, sends JSON or `FormData` to our Spring Boot controllers, and standardizes any backend error (`{ message }`) into a JavaScript `Error` with `error.status`. On success, the page stores the returned DTO in `useState` (or `AuthContext` for user/session) and passes props down to shared components like `NotebookCard`, `MasteryBar`, or `AssessmentLeaderboard`. Whenever data changes—like submitting a quiz or approving an AI draft—we either update state directly or refetch the summary so the UI stays in sync with the database."*

### Live Q&A Survival: How to Trace Any Feature on the Spot (`Ctrl + F` Pattern)
You do **not** need to memorize all 28 routes or endpoints. If the instructor points to any feature on screen and says *"Trace where this passes data,"* follow this 4-step VS Code workflow:
1. **Find the Page:** Open `App.jsx` and `Ctrl + F` a word from the browser URL (e.g. `submissions`, `validation`, `progress`) to jump to `<Page />`.
2. **Find the Trigger:** Inside `<Page>.jsx`, `Ctrl + F` `useEffect` (if on page load) or the button/form text (if on click/submit) to find the `onClick` / `onSubmit` handler.
3. **Trace the 5 Frontend Hops inside the Handler:**
   - **Input state:** What `useState` / `useSearchParams` / `FormData` is read and validated?
   - **Service call:** Which `*Service.<method>()` is called? (`F12` into `*Service.js` → `apiRequest()` in `api.js`.)
   - **Response state:** Which `set<State>(data)` runs when the Promise resolves?
   - **Props & UI:** Where is that state rendered in JSX or passed as props to a child component (`MasteryBar`, `ClassOverviewTab`, `AssessmentLeaderboard`)?
   - **Side effects:** Does it `navigate(...)`, clear `localStorage`, or refetch a list?
4. **Know the Only 3 Shortcuts:**
   - **Auth (`Login.jsx`, `Signup.jsx`, `Settings.jsx`):** Calls `useAuth().login()` / `signup()` / `updateProfile()` / `updatePal()` → `F12` jumps into `AuthContext.jsx`, where `authService` / `studentService` is called.
   - **Teacher Class Tabs (`TeacherClassDetail.jsx`):** JSX lives in `pages/class-tabs/*.jsx`, while `useState` + `teacherService` calls live one level up in `TeacherClassDetail.jsx` and flow down as props.
   - **Landing Interactive Demo (`InteractiveDemo.jsx`):** Zero API calls—`Ctrl + F` `demoContent` (`frontend/src/data/content.js`) + `useSearchParams` for URL tabs.

### A. Cross-Cutting Plumbing

1. **The API Client (`frontend/src/services/api.js` + `backend/.../exception/GlobalExceptionHandler.java`):**
   - *Analogy:* A central post office that stamps every envelope with your ID badge and translates every return-to-sender code into one clear note.
   - *How it works:* `API_BASE_URL` defaults to `import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'`. `apiRequest()` attaches `Accept: application/json`, `Authorization: Bearer <token>` (from `localStorage('learningpal_token')`), and sets `Content-Type: application/json` unless `body instanceof FormData`. `apiDownload()` handles binary file streams using `Content-Disposition` + `URL.createObjectURL(blob)`.
   - *Status Code Handling (mapped by `GlobalExceptionHandler` into `{ message }`):*
     - **`401` (Expired/Invalid Login):** `apiRequest()` wipes `learningpal_token` from `localStorage` and throws `error.status = 401`; pages call `logout()` + `navigate('/login', { replace: true })`.
     - **`403` (Forbidden / Pending Teacher):** Shows inline `role="alert"` message (e.g., pending/rejected teacher login or un-enrolled class).
     - **`404` (Hidden Cross-Tenant or Missing):** Backend returns `404` for both missing IDs and foreign-institution IDs to prevent enumeration; pages show a clean "Not found" state.
     - **`409` (Conflict):** Duplicate email on signup, already-enrolled class join, or releasing results with ungraded essays → inline error banner.
     - **`413` (Payload Too Large):** File > 10 MB (`MaxUploadSizeExceededException`) → inline upload error.
     - **`429` (Rate Limited):** Too many failed join codes or uploads (`RateLimitException`) → inline rate-limit warning.
     - **`503` (Service Unavailable):** Local LLM offline (`ServiceUnavailableException`) → disables AI buttons or shows inline notice.
2. **Auth & Route Guards (`AuthContext.jsx`, `ProtectedRoute.jsx`, `roleHome.js`):**
   - *Analogy:* A lobby security desk (`AuthProvider`) plus badge scanners on every floor (`ProtectedRoute`).
   - *Flow:* Login/Student Signup stores JWT in `localStorage('learningpal_token')` and updates `AuthContext` (`user`, `token`). On refresh, `AuthProvider` calls `GET /api/auth/me`. `ProtectedRoute` waits for `loading === false`, redirects guests to `/login`, and redirects wrong roles to `getRoleHome(user.role)`. `logout()` clears tokens, `sessionStorage`, and quiz drafts (`lp_attempt_draft_*`).
3. **State, Polling & Validation Patterns:**
   - *Where state lives:* Global (`AuthContext`, `ThemeContext`, `PalContext`), URL (`useParams`, `useSearchParams` for tabs/filters), Local (`useState`, `useRef` for timers/double-submit guards).
   - *UI states:* Every data-fetching page tracks `loading` (`NotebookLoader`), `empty` (`EmptyState`), and `error` (`role="alert"` + Retry).
   - *Polling:* `TeacherSubjectDetail.jsx` polls `aiService.getJob()` every `2000ms` via `useEffect` + `setInterval` and stops via `clearInterval` on terminal status or unmount.
   - *Validation:* Client-side checks run before `fetch` (`Signup.jsx` `PASSWORD_REGEX`, `StudentSubjectsHome.jsx` 6-char code, `TeacherSubjectDetail.jsx` PDF/DOCX check), backed by Spring `@Valid` DTO validation.
4. **How the UI Shapes Data (DTOs In → Props Out):**
   - Backend DTOs feed pure mapping tables and helpers: `MASTERY_CONFIG` (`MasteryPrimitives.jsx`), `PODIUM_TIERS` (`AssessmentLeaderboard.jsx`), `evaluateProgressPal()` / `evaluateAttemptPal()` (`palEngine.js`), and `useMemo` chart-series transforms (`ClassOverviewTab.jsx`).

### D. Feature Index (Quick Lookup — Full Chains in [DATA_FLOW.md](DATA_FLOW.md))

| Feature | Role | Route | Main API Endpoint(s) | Open First |
|---|---|---|---|---|
| Landing & Interactive Demo | Public | `/` | None (static `content.js`) | `frontend/src/components/InteractiveDemo.jsx` |
| Login | Public | `/login` | `POST /api/auth/login` | `frontend/src/pages/Login.jsx` |
| Signup (Student / Pending Teacher) | Public | `/signup` | `POST /api/auth/signup` | `frontend/src/pages/Signup.jsx` |
| My Classes & Join by Code | `STUDENT` | `/student` | `GET /api/student/classes`, `POST .../join` | `frontend/src/pages/StudentSubjectsHome.jsx` |
| Class Workspace & File Download | `STUDENT` | `/student/classes/:classId` | `GET /api/student/classes/{id}`, `.../files/{fid}/download` | `frontend/src/pages/SubjectDashboard.jsx` |
| Take Quiz & Submit | `STUDENT` | `/student/classes/:classId/assessments/:id/take` | `POST .../attempts`, `.../violations`, `.../submit` | `frontend/src/pages/TakeAssessment.jsx` |
| Attempt Result & Leaderboard | `STUDENT` | `/student/classes/:classId/attempts/:id/result` | `GET .../attempts/{id}/result`, `.../leaderboard` | `frontend/src/pages/AttemptResult.jsx` |
| Overall / Class Progress | `STUDENT` | `/student/classes/:classId/progress` | `GET /api/student/classes/{id}/progress` | `frontend/src/pages/StudentProgress.jsx` |
| Topic Detail, Complete & Ratings | `STUDENT` | `/student/classes/:classId/progress/topics/:id` | `GET .../topics/{id}`, `POST/DELETE .../complete`, `PUT .../rating` | `frontend/src/pages/TopicProgressDetail.jsx` |
| Usability Survey | `STUDENT`, `TEACHER` | `/feedback/survey` | `GET/POST /api/survey` | `frontend/src/pages/UsabilitySurvey.jsx` |
| Settings & Pal Preferences | All Roles | `/settings` | `PATCH /api/auth/profile`, `PATCH /api/student/pal` | `frontend/src/pages/Settings.jsx` |
| Teacher Desk & Create Class | `TEACHER` | `/teacher` | `GET/POST /api/teacher/classes` | `frontend/src/pages/TeacherHome.jsx` |
| Class Cockpit (5 Tabs) | `TEACHER` | `/teacher/classes/:id` | `GET .../roster`, `.../overview`, `.../interventions`, `.../ratings-summary` | `frontend/src/pages/TeacherClassDetail.jsx` |
| Submissions, Release & Preview | `TEACHER` | `/teacher/classes/:classId/assessments/:assessmentId/submissions` | `GET .../submissions`, `POST .../release-results`, `GET .../leaderboard` | `frontend/src/pages/TeacherAssessmentSubmissions.jsx` |
| Student Diagnostic Profile | `TEACHER` | `/teacher/classes/:classId/students/:studentId` | `GET /api/teacher/classes/{cid}/students/{sid}` | `frontend/src/pages/TeacherStudentDetail.jsx` |
| Attempt Review, Override & AI Suggest | `TEACHER` | `/teacher/classes/:classId/students/:studentId/attempts/:attemptId` | `PUT .../grade`, `POST .../ai-suggest` | `frontend/src/pages/TeacherAttemptReview.jsx` |
| Validation Lab (Hub, Label, Report) | `TEACHER` | `/teacher/classes/:classId/validation*` | `GET .../validation/students`, `PUT .../topics/{tid}`, `GET .../report` | `frontend/src/pages/TeacherValidationHub.jsx` |
| My Subjects Directory | `TEACHER` | `/teacher/subjects` | `GET/POST/PUT/DELETE /api/teacher/subjects` | `frontend/src/pages/TeacherSubjects.jsx` |
| Subject Studio, Upload & AI Drafting | `TEACHER` | `/teacher/subjects/:subjectId` | `/api/teacher/subjects/{id}/...`, `/files`, `/ai/generate`, `/ai/jobs/{id}` | `frontend/src/pages/TeacherSubjectDetail.jsx` |
| Admin Approvals, Users & Classes | `ADMIN` | `/admin` | `GET/POST /api/admin/teachers/pending`, `/users`, `/classes` | `frontend/src/pages/AdminHome.jsx` |
| Admin Validation & Evaluation | `ADMIN` | `/admin/validation`, `/admin/evaluation` | `GET /api/admin/validation/report`, `/ratings/*`, `/survey/*` | `frontend/src/pages/AdminEvaluationDashboard.jsx` |
| Super Admin Console | `SUPER_ADMIN` | `/super` | `GET/POST /api/super/institutions`, `/users` | `frontend/src/pages/SuperAdminDashboard.jsx` |

### C. Four Flagship Flows (Sequence Diagrams)

#### 1. Login & Role-Based Redirect
```mermaid
sequenceDiagram
  participant U as User (Login.jsx)
  participant C as AuthContext
  participant A as apiRequest (api.js)
  participant B as AuthController / AuthService
  participant G as ProtectedRoute
  U->>C: login({ email, password })
  C->>A: POST /api/auth/login
  A->>B: JSON credentials
  B-->>A: 200 { token, user } (or 401/403)
  A-->>C: Save learningpal_token in localStorage
  C-->>U: navigate(getRoleHome(user.role))
  U->>G: Render /student | /teacher | /admin | /super
  G-->>U: Allow children (or redirect if wrong role)
```

#### 2. Taking & Submitting a Quiz and Seeing Results
```mermaid
sequenceDiagram
  participant S as Student (TakeAssessment.jsx)
  participant SVC as studentService / api.js
  participant C as StudentAssessmentController
  participant G as Grading & GapAnalysisService
  participant R as AttemptResult.jsx
  S->>SVC: startAttempt(assessmentId)
  SVC->>C: POST /api/student/assessments/{id}/attempts
  C-->>S: StartAttemptResponseDto (questions, startedAt, strictMode)
  Note over S: 1s timer + localStorage draft + recordViolation()
  S->>SVC: submitAttempt(attemptId, answers)
  SVC->>C: POST /api/student/attempts/{id}/submit
  C->>G: Grade + recompute StudentTopicMastery
  G-->>S: SubmitAttemptResponse { attemptId }
  S->>R: navigate(.../attempts/{id}/result)
  R->>SVC: getAttemptResult(attemptId)
  SVC->>C: GET /api/student/attempts/{id}/result
  C-->>R: AttemptResultDto (scorecard + questionReviews)
```

#### 3. Draft Questions with AI (Start, Poll, Review, Edit, Approve)
```mermaid
sequenceDiagram
  participant T as TeacherSubjectDetail.jsx
  participant AI as aiService / api.js
  participant C as TeacherAiController
  participant W as AiGenerationWorkerService
  T->>AI: createJob(subjectId, fileId, config)
  AI->>C: POST /api/teacher/subjects/{sid}/files/{fid}/ai/generate
  C-->>T: AiGenerationJobDto (QUEUED / RUNNING)
  loop Every 2000ms via useEffect setInterval
    T->>AI: getJob(jobId)
    AI->>C: GET /api/teacher/ai/jobs/{jobId}
    C-->>T: Progress & status
  end
  W-->>C: Status = COMPLETED
  T->>AI: getDrafts(jobId)
  AI->>C: GET /api/teacher/ai/jobs/{jobId}/drafts
  C-->>T: [AiQuestionDraftDto]
  T->>AI: updateDraft(id) / approveDraft(id) / approveSelected(jobId, ids)
  AI->>C: PATCH /api/teacher/ai/drafts/{id} & POST .../approve
  C-->>T: Published TeacherQuestionDto in Question Bank
```

#### 4. Class Leaderboard & Results Release
```mermaid
sequenceDiagram
  participant T as TeacherAssessmentSubmissions.jsx
  participant S as AttemptResult.jsx
  participant SVC as teacherService / studentService
  participant C as Teacher / Student Controllers
  participant L as AssessmentReleaseAndLeaderboardService
  S->>SVC: getAttemptResult(attemptId)
  SVC->>C: GET /api/student/attempts/{id}/result
  C-->>S: resultsReleased = false -> "Results Pending Release"
  T->>SVC: releaseAssessmentResults(classId, assessmentId)
  SVC->>C: POST /api/teacher/classes/{cid}/assessments/{aid}/release-results
  C->>L: Verify 0 ungraded essays & release
  L-->>T: Updated status + reload submissions
  S->>SVC: getAttemptResult(id) + getClassAssessmentLeaderboard(cid, aid)
  SVC->>C: GET .../leaderboard
  C->>L: Build Top-10 short-name podium + #11+ rank
  L-->>S: AssessmentLeaderboardDto -> AssessmentLeaderboard.jsx
```

### Key Terms (One-Line Meanings)
- **SPA (Single Page Application):** One HTML page where React Router swaps views without full browser reloads.
- **Controlled Component:** Form input whose value is driven by React `useState` and updated via `onChange`.
- **Stale Closure:** A hook callback referencing an outdated variable because it was omitted from the dependency array.
- **Cleanup Function:** Function returned by `useEffect` that cancels timers/listeners before re-run or unmount.
- **Prop Drilling:** Passing props through many middle components—solved for auth/theme/Pal using React Context.
- **JWT (JSON Web Token):** Signed bearer token sent in the `Authorization` header to authenticate stateless REST calls.
- **`FormData`:** Browser API for `multipart/form-data` binary file uploads (PDF/DOCX).
- **XSS (Cross-Site Scripting):** Injecting malicious scripts into a page—mitigated by React JSX escaping (no `dangerouslySetInnerHTML`).

### Verified Numbers Worth Knowing
| Metric | Verified Count | Where Verified |
|---|---|---|
| **Authenticated Roles** | **4** (`STUDENT`, `TEACHER`, `ADMIN`, `SUPER_ADMIN`) | `frontend/src/utils/roleHome.js` |
| **Routes in `App.jsx`** | **35** `<Route>` entries (3 public, 31 protected, 1 `*` 404) | `frontend/src/App.jsx` |
| **Page Files** | **27** in `pages/` (26 routed + 1 unused `StudentHome.jsx`) + **5** in `pages/class-tabs/` | `frontend/src/pages/` |
| **Shared Components** | **21** `.jsx` files | `frontend/src/components/` |
| **REST Service Files** | **8** `.js` files (`api.js` + 7 domain services) | `frontend/src/services/` |
| **React Contexts** | **3** (`AuthContext`, `ThemeContext`, `PalContext`) | `App.jsx`, `context/`, `FloatingPal.jsx` |
| **`dangerouslySetInnerHTML`** | **0** | Full `frontend/src/` scan |
| **Frontend Automated Tests** | **0** (manual testing + audits) | `frontend/package.json` & `frontend/src/` |
| **Backend Automated Tests** | **29** test files / **287** `@Test` methods | `backend/src/test/` |
