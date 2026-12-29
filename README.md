# CodeClimb

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 4.1.2](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React 19.3](https://img.shields.io/badge/React-19.3-61DAFB?style=flat-square&logo=react&logoColor=111318)
![Vite 8.3](https://img.shields.io/badge/Vite-8.3-646CFF?style=flat-square&logo=vite&logoColor=white)
![MySQL 9.3](https://img.shields.io/badge/MySQL-9.3-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-V1%E2%80%93V12-CC0200?style=flat-square&logo=flyway&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT%20%28JJWT%200.12.6%29-000000?style=flat-square&logo=jsonwebtokens&logoColor=white)

**CodeClimb** is a full-stack DSA and coding practice platform built with **Java 21**, **Spring Boot 4.1.2**, **React 19.3**, **Vite 8.3**, and **MySQL 9.3**. It delivers a complete end-to-end competitive programming and learning workflow across **8 integrated student features** — Practice Problems, Bookmarked Problems, DSA Learning Roadmap, Coding Activity Calendar, Student Leaderboard, Personal Notes, Achievements & Badges, and Timed Coding Contests — plus a role-protected Admin Console for managing problems, test cases, and contests.

> **Project Status:** Feature-complete locally (`Flyway V1–V12`, `25` curated problems, `122` test cases, `395+` backend tests, `134` frontend tests). A hardened `prod` Spring Boot configuration profile is included for future deployment. **No publicly hosted live demo is currently deployed** — follow the [Demo Student Account Setup](#demo-student-account-setup) below to explore locally in minutes.

---

## Table of Contents

- [Project Overview & Objectives](#project-overview--objectives)
- [Screenshots Gallery](#screenshots-gallery)
- [Features](#features)
  - [Student Features (All 8)](#student-features-all-8)
  - [Admin Features](#admin-features)
- [Problem Bank Overview](#problem-bank-overview)
- [Supported Programming Languages](#supported-programming-languages)
- [Technology Stack](#technology-stack)
- [Architecture Overview](#architecture-overview)
- [Project Folder Structure](#project-folder-structure)
- [Demo Student Account Setup](#demo-student-account-setup)
- [Local Installation & Execution](#local-installation--execution)
- [Environment Variables](#environment-variables)
- [Hosted Code Execution](#hosted-code-execution)
- [API Overview](#api-overview)
- [Testing & Verification](#testing--verification)
- [Security Considerations](#security-considerations)
- [Repository Information & Current Limitations](#repository-information--current-limitations)

---

## Project Overview & Objectives

CodeClimb demonstrates real-world, production-minded full-stack engineering without AI gimmicks or insecure local code execution:

- **Focused landing & student experience:** A minimal top navbar (CodeClimb SVG logo, `Home`, and account actions) paired with an animated CSS 3D floating mountain island hero on the landing page, and all eight feature cards organized inside the authenticated Student Dashboard.
- **Safe multi-language execution:** Separates custom-input **Run Code**, visible **Run Samples**, and official hidden/visible **Submit** through a hosted Judge0-compatible sandbox — never using local `ProcessBuilder` or Docker execution of untrusted code.
- **Strict data isolation:** Contest submissions are strictly isolated from ordinary practice statistics, activity streaks, achievements, and the global student leaderboard via `NOT EXISTS` checks and pre-execution linking on `contest_submissions`.
- **Role-based security:** Stateless JWT auth (stored strictly in React memory, never `localStorage`), BCrypt hashing, `ROLE_STUDENT` vs. `ROLE_ADMIN` isolation, and zero hardcoded secrets.

---

## Screenshots Gallery

All screenshots below are genuine captures from the running local application (`1280×800`, 100% zoom). Student-facing screens display the generic **Demo Student** identity for privacy, with zero passwords, tokens, or personal emails exposed.

### Redesigned Landing Page (Animated 3D Floating Mountain Island)
![CodeClimb Redesigned Landing Page](docs/screenshots/01-landing-page.png)

### Student Dashboard (8 Individual Feature Cards)
![CodeClimb Student Dashboard](docs/screenshots/02-student-dashboard.png)

### Practice Problems Catalog
![CodeClimb Practice Problems](docs/screenshots/03-practice-problems.png)

### Bookmarked Problems
![CodeClimb Bookmarked Problems](docs/screenshots/04-bookmarked-problems.png)

### DSA Learning Roadmap
![CodeClimb DSA Learning Roadmap](docs/screenshots/05-dsa-roadmap.png)

### Coding Activity Calendar
![CodeClimb Coding Activity Calendar](docs/screenshots/06-activity-calendar.png)

### Student Leaderboard
![CodeClimb Student Leaderboard](docs/screenshots/07-student-leaderboard.png)

### Personal Notes
![CodeClimb Personal Notes](docs/screenshots/08-personal-notes.png)

### Achievements & Badges
![CodeClimb Achievements and Badges](docs/screenshots/09-achievements-badges.png)

### Coding Contests
![CodeClimb Coding Contests](docs/screenshots/10-coding-contests.png)

### Admin Console — Problem Management
![CodeClimb Admin Problem Management](docs/screenshots/11-admin-console.png)

---

## Features

### Student Features (All 8)

1. **Practice Problems (`/problems`, `/problems/:id/solve`)**
   - 25 curated DSA problems across 12 canonical topics (`10 Easy`, `10 Medium`, `5 Hard`), paginated at 10 per page with solved progress.
   - Case-insensitive search (title, `#ID`, topic, description), difficulty/topic/status filters, sorting, and URL-synced filter state.
   - Embedded **Monaco Editor** (`codeclimb-midnight` theme), per-student/problem/language draft persistence (`localStorage` for source code only), `Use Sample Input` (`"No input"` normalized cleanly), **Run Code** (`POST /api/execute`), **Run Samples** (`POST /api/problems/{id}/run-samples`), graded **Submit** (`POST /api/submissions`) with safe non-leaky diagnostics, and **Previous Submissions** tab with `Load in Editor`.
2. **Bookmarked Problems (`/bookmarks`)** *(Flyway `V9`)*
   - Persistent per-student bookmark toggle across the catalog, problem details, and workspace, backed by `student_bookmarks` with unique `(student_id, problem_id)`.
3. **DSA Learning Roadmap (`/roadmap`)** *(Flyway `V10`)*
   - Structured beginner-to-advanced path spanning **4 stages** and **12 canonical topics** with server-enforced prerequisite tracking, automatic solved badges from accepted practice solutions, manual completion toggles, and progress reset.
4. **Coding Activity Calendar (`/dashboard#activity-calendar`)**
   - GitHub-style daily heatmap derived from completed ordinary practice submissions (excludes `PENDING`, `RUNNING`, and contest submissions), with year-by-year selector, active days, accepted counts, and accurate cross-year current/longest streaks.
5. **Student Leaderboard (`/leaderboard`)**
   - Paginated global rankings across `ROLE_STUDENT` accounts only (admins, emails, and passwords excluded), ranked deterministically by distinct accepted practice solves → Hard → Medium → Easy → earliest achievement timestamp → user ID.
6. **Personal Notes (`/notes` & Workspace Notes tab)** *(Flyway `V11`)*
   - Private per-student study notes per problem (`student_problem_notes`) for approaches, edge cases, complexity observations, and revision reminders, with strict ownership isolation.
7. **Achievements & Badges (`/achievements` + Dashboard Summary Card)**
   - **17 dynamic badges** across 5 categories (`MILESTONES`, `DIFFICULTY`, `CONSISTENCY`, `TOPICS`, `LEARNING`) computed directly from real database records with progress bars, category filters, earned dates, and honest catalog locks (`50` and `100` problem milestones remain locked until the catalog exceeds 25 problems).
8. **Coding Contests (`/contests`, `/contests/:id`, `/contests/:id/problems/:problemId`)** *(Flyway `V12`)*
   - Complete timed contest lifecycle (`DRAFT`, `UPCOMING`, `ONGOING`, `COMPLETED`, `CANCELLED`) using UTC persistence and local timezone display.
   - Server-enforced registration, anti-spoiler problem hiding before start, live countdown banner wrapping the existing Monaco workspace, `POINTS` / `BINARY` scoring with wrong-attempt penalties, deterministic contest leaderboards, and strict isolation from practice statistics.

**Plus Dashboard, Profile & Submission History:**
- Student Dashboard (`/dashboard`, guarded by `StudentRoute` — redirects guests to `/login` and admins to `/admin`) with KPI strip, 8-card feature hub, 12-topic performance analytics (honest `NOT_ATTEMPTED` / `INSUFFICIENT_DATA` / weak-topic states), Activity Calendar, Badges summary card, Quick Actions, Recent Activity, and searchable/filterable Submission History.
- Profile Management (`/profile`) with editable name/email, BCrypt password change, and authenticated JPEG/PNG/WEBP avatar upload (5 MB max).

### Admin Features (`/admin`, `/admin/contests`)
- Role-restricted console (`ROLE_ADMIN` required at both `SecurityConfig` and controller layers).
- **Problem Management CRUD** with difficulty KPI counts, search, difficulty filter, and topic assignment.
- **Test Case Management CRUD** supporting visible sample and hidden grading cases (including empty `inputData` via `@NotNull` for problems like *Hello World*).
- **Contest Management Console** (`/admin/contests`): create drafts, edit `DRAFT`/`UPCOMING` contests (atomic bulk delete + flush before re-insert), publish, cancel, pick problems with custom points, inspect registrations/participation stats, and view contest leaderboards.

---

## Problem Bank Overview

After Flyway migrations `V1–V12`, CodeClimb includes **25 curated problems** and **122 verified test cases** (**48 visible sample**, **74 hidden**): **10 Easy**, **10 Medium**, **5 Hard** across all **12 canonical topics** (`Fundamentals`, `Mathematics`, `Arrays`, `Strings`, `Hashing`, `Searching`, `Sorting`, `Stacks & Queues`, `Recursion`, `Dynamic Programming`, `Graphs`, `Matrices`).

An opt-in JUnit 5 verification runner (`ProblemBankVerificationTest`) with 25 Java reference solutions is provided under `backend/src/test/java/com/codearena/verification/`.

---

## Supported Programming Languages

All practice problems and contests execute safely via the hosted Judge0-compatible API in **5 languages**:

- **Java** (`Solution.java`)
- **Python 3** (`solution.py`)
- **C** (`solution.c`)
- **C++** (`solution.cpp`)
- **JavaScript** (`solution.js`, Node.js stdin)

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Frontend** | React 19.3, Vite 8.3, Monaco Editor (`@monaco-editor/react` 4.7, `monaco-editor` 0.57), Oxlint 1.90, custom CSS 3D + SVG |
| **Backend** | Java 21 LTS, Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation), Maven Wrapper |
| **Auth & Security** | Stateless JWT (`JJWT 0.12.6`), Spring Security RBAC, BCrypt password hashing |
| **Database** | MySQL 9.3, Hibernate/JPA (`ddl-auto=none`), Flyway migrations (`V1–V12`) |
| **Code Execution** | Hosted Judge0-compatible API (OnlineCompiler.io) via Spring `RestClient` |
| **Testing** | JUnit 5, Spring Boot Test / MockMvc, Spring Security Test, Node.js built-in test runner (`node --test`) |

---

## Architecture Overview

```mermaid
flowchart LR
    Frontend["React 19 + Vite 8<br/>(localhost:5173)<br/>In-Memory JWT · Request Cache · Monaco"]
    API["REST API<br/>(JSON · Bearer JWT)"]
    Backend["Spring Boot 4.1.2<br/>(localhost:8080)<br/>SecurityConfig · Controllers · Services"]
    DB[("MySQL 9.3<br/>(localhost:3360/codearena)<br/>Flyway V1–V12")]
    Sandbox["Hosted Judge0-Compatible API<br/>(OnlineCompiler.io)<br/>Sandboxed Execution"]
    Storage[("Local Disk Storage<br/>Profile Photos<br/>(gitignored)")]

    Frontend --> API
    API --> Backend
    Backend -->|JDBC / JPA| DB
    Backend -->|HTTPS + API Key| Sandbox
    Backend -->|Validated Upload/Read| Storage
```

- **Contest submission isolation:** Every contest submission delegates to `SubmissionService.submitForContest(...)`, linking `contest_submissions` immediately on `PENDING` save before hosted execution begins. All 13 practice queries in `SubmissionRepository` enforce `NOT EXISTS (... contest_submissions ...)` so contest submissions never inflate practice stats, streaks, achievements, or the global student leaderboard.
- **Single CORS source:** `SecurityConfig` is the sole CORS configuration driven by `CORS_ALLOWED_ORIGINS` (HTTPS-only when `codeclimb.cors.require-https=true` in `prod`).
- **Frontend state & caching:** JWT lives strictly in React memory (`AuthContext`); `requestCache.js` deduplicates and caches requests per session key, cleared immediately on login, logout, or `401`.

---

## Project Folder Structure

*(Local workspace folder is `CodeArena/`; the GitHub repository is **CodeClimb**.)*

```text
CodeArena/
├── .env.example                            # Placeholder env-var template (no secrets)
├── .gitignore                              # Excludes secrets, .env, uploads, backups, build output
├── README.md                               # Project documentation
├── docs/
│   └── screenshots/                        # Fresh 1280×800 screenshots (01–11)
├── backend/
│   ├── mvnw / mvnw.cmd                     # Maven wrapper scripts
│   ├── pom.xml                             # Spring Boot 4.1.2 / Java 21 dependencies
│   └── src/
│       ├── main/java/com/codearena/
│       │   ├── client/                     # HostedCodeExecutionClient
│       │   ├── config/                     # AdminUserInitializer, DemoStudentInitializer, AppConfig, WebConfig
│       │   ├── controller/                 # Auth, Student, Problem, Execution, Submission, Bookmark,
│       │   │                               # Roadmap, Leaderboard, Note, Achievement, Contest & Admin controllers
│       │   ├── dto/                        # Request & response DTOs
│       │   ├── entity/                     # JPA entities & enums
│       │   ├── exception/                  # Domain exceptions & GlobalExceptionHandler
│       │   ├── repository/                 # Spring Data JPA repositories
│       │   ├── security/                   # SecurityConfig, JwtAuthenticationFilter
│       │   └── service/                    # Business logic & provisioning services
│       ├── main/resources/
│       │   ├── application.properties      # Local-dev defaults (no hardcoded secrets)
│       │   ├── application-prod.properties # Hardened prod profile
│       │   └── db/migration/               # Flyway migrations V1–V12
│       └── test/                           # Unit, MockMvc, security & opt-in verification tests
└── frontend/
    ├── public/favicon.svg                  # Custom geometric mountain-peak CodeClimb favicon
    ├── src/
    │   ├── App.jsx / App.css               # Routing, guards (StudentRoute/AdminRoute), Midnight Graphite CSS
    │   ├── components/                     # Navbar, Hero, MountainIslandHero, CodeClimbLogo, LandingSections,
    │   │                                   # Dashboard, Features, Problems, CodingWorkspace, ContestWorkspace, etc.
    │   ├── context/                        # AuthContext (in-memory JWT), BookmarkContext
    │   ├── hooks/                          # useProfilePhoto, useBookmarks
    │   ├── pages/                          # Profile, Roadmap, Leaderboard, Notes, Achievements, Contests,
    │   │                                   # AdminProblems, AdminContests
    │   ├── services/                       # api.js centralized REST client
    │   └── utils/                          # Pure helpers & session-isolated cache
    └── test/                               # Node.js built-in unit tests (*.test.js)
```

---

## Demo Student Account Setup

> **Important:** CodeClimb does **not** hardcode credentials, expose admin passwords, or ship authentication bypasses. Because no public hosted demo is currently deployed, recruiters and reviewers can provision a dedicated **student-only** demo account locally using environment variables via `DemoStudentInitializer`.

1. Choose your own temporary local demo values (never commit them):

```powershell
$env:DEMO_STUDENT_USERNAME = "demo_student"
$env:DEMO_STUDENT_EMAIL = "demo.student@example.com"
$env:DEMO_STUDENT_PASSWORD = "<choose-a-strong-password-min-8-chars>"
$env:DEMO_STUDENT_FULL_NAME = "Demo Student"
```

2. Start the backend normally (see [Local Installation & Execution](#local-installation--execution)).
3. On startup, `DemoStudentInitializer`:
   - Provisions the account strictly with role **`STUDENT`** (never `ADMIN`) and a BCrypt-hashed password.
   - Skips silently if any of the three variables (`USERNAME`, `EMAIL`, `PASSWORD`) is unset.
   - Never overwrites, modifies, or downgrades any existing user account (student or admin).
   - Never logs the raw password.
4. Open `http://localhost:5173/login`, sign in with the demo credentials you set, and explore the **Student Dashboard** and all 8 features.

*(To bootstrap an administrator for local testing, use the separate opt-in `ADMIN_INITIAL_USERNAME`, `ADMIN_INITIAL_EMAIL`, and `ADMIN_INITIAL_PASSWORD` variables — never share admin credentials publicly.)*

---

## Local Installation & Execution

### Prerequisites
- **JDK 21** (`java -version`)
- **Node.js 20+** and **npm** (`node -v`, `npm -v`)
- **MySQL Server 9.3** (listening on port `3360` by default; override via `DB_PORT`)
- **OnlineCompiler.io API key** *(optional to boot; required for live Run Code / Run Samples / Submit)*

### 1. Database & Flyway Migrations
Start MySQL (`Get-Service MySQL93` on Windows). Flyway automatically applies `V1` through `V12` against `codearena` on backend startup (`ddl-auto=none`, `baseline-on-migrate=false`):
- `V1–V5`: `users`, profile photo path, `problems`, seed problems, `test_cases`, `submissions`
- `V6–V8`: `topic` column, test-case backfill, curated 25-problem / 122-test-case bank
- `V9`: `student_bookmarks`
- `V10`: `roadmap_steps`, `roadmap_step_prerequisites`, `student_roadmap_progress`
- `V11`: `student_problem_notes`
- `V12`: `contests`, `contest_problems`, `contest_registrations`, `contest_submissions`

### 2. Start the Backend (PowerShell)
```powershell
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<your-random-secret-at-least-32-bytes>"

# Optional — required only for live code execution
# $env:CODE_EXECUTION_API_KEY = "<your-hosted-execution-api-key>"

# Optional — dedicated demo student account (STUDENT role only)
# $env:DEMO_STUDENT_USERNAME = "demo_student"
# $env:DEMO_STUDENT_EMAIL = "demo.student@example.com"
# $env:DEMO_STUDENT_PASSWORD = "<strong-password-min-8-chars>"

cd backend
.\mvnw.cmd spring-boot:run
```

Backend runs on `http://localhost:8080` (`PORT`).

### 3. Start the Frontend
```powershell
cd frontend
npm install
npm run dev
```

Frontend runs on `http://localhost:5173`. Set `VITE_API_BASE_URL` inside `frontend/.env` if pointing to another backend URL.

---

## Environment Variables

See [.env.example](.env.example) for the complete placeholder template (no real secrets).

| Variable | Required? | Purpose |
|---|---|---|
| `DB_PASSWORD` | **Yes** | MySQL password (no fallback default) |
| `JWT_SECRET` | **Yes** | HMAC-SHA256 signing key (min 32 UTF-8 bytes enforced at startup) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME` | Dev defaults (`localhost`, `3360`, `codearena`, `root`); **Required in `prod`** | MySQL connection settings |
| `CORS_ALLOWED_ORIGINS` | Dev default `http://localhost:5173`; **HTTPS-only in `prod`** | Trusted frontend origins |
| `CODE_EXECUTION_API_URL`, `CODE_EXECUTION_API_KEY` | Key required for live execution & `prod` | Hosted Judge0-compatible sandbox |
| `PROFILE_PHOTO_STORAGE_DIR` | Default `uploads/profile-photos`; durable volume in `prod` | Uploaded avatar storage path |
| `DEMO_STUDENT_USERNAME`, `DEMO_STUDENT_EMAIL`, `DEMO_STUDENT_PASSWORD`, `DEMO_STUDENT_FULL_NAME` | Optional | Opt-in demo `STUDENT` provisioning (never overwrites existing users) |
| `ADMIN_INITIAL_USERNAME`, `ADMIN_INITIAL_EMAIL`, `ADMIN_INITIAL_PASSWORD`, `ADMIN_INITIAL_FULL_NAME` | Optional | Opt-in initial `ADMIN` provisioning |
| `VITE_API_BASE_URL` | Default `http://localhost:8080` | Frontend API base URL |

---

## Hosted Code Execution

Student code is **never** compiled or executed on the application host (`ProcessBuilder` and Docker-in-Docker are strictly disallowed). Requests are bounded by payload limits (64 KB source, 16 KB stdin, 64 KB output) and forwarded over HTTPS by `HostedCodeExecutionClient` to a Judge0-compatible endpoint (`OnlineCompiler.io`). Network errors, timeouts, and HTTP `429` rate limits are classified cleanly without leaking API key names or raw provider internals.

---

## API Overview

Protected endpoints require `Authorization: Bearer <token>`.

| Area | Access | Endpoints |
|---|---|---|
| **Auth** | Public | `POST /api/auth/register`, `POST /api/auth/login` |
| **Student Profile & Stats** | `ROLE_STUDENT` | `GET/PUT /api/student/me`, `PUT /api/student/me/password`, `GET /api/student/dashboard-stats`, `GET /api/student/activity-calendar`, `GET/POST/DELETE /api/student/me/photo` |
| **Bookmarks** | `ROLE_STUDENT` | `GET /api/student/bookmarks`, `POST/DELETE /api/student/bookmarks/{problemId}`, `GET /api/student/bookmarks/{problemId}/status` |
| **DSA Roadmap** | `ROLE_STUDENT` | `GET /api/student/roadmap`, `GET /api/student/roadmap/progress`, `POST/DELETE /api/student/roadmap/steps/{stepId}/complete`, `DELETE /api/student/roadmap/progress` |
| **Leaderboard** | `ROLE_STUDENT` | `GET /api/student/leaderboard`, `GET /api/student/leaderboard/me` |
| **Personal Notes** | `ROLE_STUDENT` | `GET /api/student/notes`, `GET/PUT/DELETE /api/student/notes/{problemId}` |
| **Achievements** | `ROLE_STUDENT` | `GET /api/student/achievements`, `GET /api/student/achievements/summary`, `GET /api/student/achievements/progress` |
| **Student Contests** | `ROLE_STUDENT` | `GET /api/student/contests`, `GET /api/student/contests/{id}`, `POST/DELETE /api/student/contests/{id}/register`, `POST /api/student/contests/{id}/submit`, `GET /api/student/contests/{id}/submissions`, `GET /api/student/contests/{id}/leaderboard` |
| **Problems & Samples** | Authenticated | `GET /api/problems`, `GET /api/problems/{id}`, `GET /api/problems/{id}/samples`, `POST /api/problems/{id}/run-samples` |
| **Execution & Practice** | Authenticated | `POST /api/execute`, `GET /api/submissions`, `GET /api/submissions/{id}`, `POST /api/submissions` |
| **Admin** | `ROLE_ADMIN` | `GET /api/admin/me`, CRUD `/api/admin/problems`, CRUD `/api/admin/problems/{problemId}/test-cases`, CRUD + lifecycle `/api/admin/contests` |

---

## Testing & Verification

### Backend
From `backend/`:
```powershell
# Offline unit, controller, security & provisioning suite
$env:JWT_SECRET = "<test-secret-at-least-32-bytes>"
.\mvnw.cmd test '-Dtest=!CodearenaBackendApplicationTests'

# Full clean suite (requires live MySQL + DB_PASSWORD for contextLoads)
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<test-secret-at-least-32-bytes>"
.\mvnw.cmd clean test
```
Latest verified totals: **399/399 executable tests passed** (includes `DemoStudentInitializerTest` 4/4, `ContestServiceTest` 7/7, `ContestControllerSecurityTest` 5/5, `ContestSubmissionIsolationTest` 5/5, `AchievementServiceTest` 8/8, `NoteServiceTest` 5/5, etc.). `ProblemBankVerificationTest` is skipped by default (opt-in live execution runner), and `CodearenaBackendApplicationTests.contextLoads` requires `DB_PASSWORD` + live MySQL.

### Frontend
From `frontend/`:
```powershell
npm test        # 134 / 134 passed (28 suites, node --test)
npm run lint    # 0 errors, 8 pre-existing warnings
npm run build   # Vite production build
```

---

## Security Considerations

- Zero hardcoded database passwords, JWT secrets, API keys, or demo/admin credentials anywhere in source code.
- In-memory JWT storage (cleared on logout or `401` expiry); session-isolated API request caching.
- Minimum 8-character BCrypt-hashed passwords and minimum 32-byte UTF-8 `JWT_SECRET`.
- Hidden test-case inputs, expected outputs, actual outputs, and stderr are never exposed to students.
- Contest submissions are linked before hosted execution and excluded from all 13 practice analytics queries.
- Hardened `application-prod.properties` enforces TLS MySQL, HTTPS-only CORS, `ddl-auto=none`, and suppressed stack traces.

---

## Repository Information & Current Limitations

- **GitHub Repository:** `https://github.com/Veereshpanchal-26/CodeClimb` (branch `main`; local workspace folder `CodeArena/`).
- **No AI features:** Built purely as a deterministic Java full-stack DSA practice platform.
- **Deployment status:** Ready for local review and future cloud deployment; no live public deployment URL is configured yet.
- **Known pre-deployment items:**
  - Application-level API rate limiting is recommended before exposing `/api/auth/**` and execution endpoints publicly.
  - Local disk avatar storage (`PROFILE_PHOTO_STORAGE_DIR`) should move to cloud object storage (e.g., S3/GCS) for horizontally scaled hosting.
  - Browser reloads clear the in-memory JWT until an `HttpOnly` refresh-token mechanism is added.
