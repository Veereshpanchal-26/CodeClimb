# CodeClimb

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 4.1.2](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React 19.3](https://img.shields.io/badge/React-19.3-61DAFB?style=flat-square&logo=react&logoColor=111318)
![Vite 8.3](https://img.shields.io/badge/Vite-8.3-646CFF?style=flat-square&logo=vite&logoColor=white)
![MySQL 9.3](https://img.shields.io/badge/MySQL-9.3-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-V1%E2%80%93V8-CC0200?style=flat-square&logo=flyway&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT%20%28JJWT%200.12.6%29-000000?style=flat-square&logo=jsonwebtokens&logoColor=white)

CodeClimb is a full-stack DSA and coding practice platform built with **Java 21**, **Spring Boot 4.1.2**, **React 19.3**, **Vite 8.3**, and **MySQL 9.3**. Students can register and sign in, explore a curated 25-problem bank across 12 programming topics, write and execute code in an embedded Monaco editor against a hosted Judge0-compatible sandbox, run visible sample test cases, submit solutions for automated hidden/visible grading, and track topic-wise performance analytics and submission history. Administrators manage problems and test cases through a role-protected management console.

> **Status:** CodeClimb is actively developed and configured for **local development**, with a hardened `prod` configuration profile ready for future deployment. Production hosting/deployment is **not** complete yet.

---

## Table of Contents

- [Project Objectives](#project-objectives)
- [Screenshots](#screenshots)
- [Features](#features)
- [Problem Bank Overview](#problem-bank-overview)
- [Supported Languages](#supported-languages)
- [Technology Stack](#technology-stack)
- [Architecture Overview](#architecture-overview)
- [Project Folder Structure](#project-folder-structure)
- [Local Setup (Windows)](#local-setup-windows)
- [MySQL Setup & Migrations](#mysql-setup--migrations)
- [Backend Startup](#backend-startup)
- [Frontend Startup](#frontend-startup)
- [Environment Variables](#environment-variables)
- [Production Configuration Requirements](#production-configuration-requirements)
- [API Overview](#api-overview)
- [Testing Commands](#testing-commands)
- [Security Considerations](#security-considerations)
- [Current Limitations & Production Risks](#current-limitations--production-risks)

---

## Project Objectives

CodeClimb brings the core coding-practice workflow together in one cohesive full-stack application:

- Organized problem discovery with search (title, `#ID`, topic, description), difficulty/topic/status filtering, sorting, URL-synced filter state, and pagination.
- Safe, sandboxed code execution separating custom-input **Run Code**, visible **Run Samples**, and official graded **Submit**.
- Actionable, non-leaky evaluation diagnostics (hidden test-case inputs, expected outputs, actual outputs, and stderr are never exposed to students).
- Database-backed student analytics including difficulty breakdowns, consecutive-day streak, and 12-topic mastery/weak-topic metrics.
- Role-separated administration for maintaining problems, topic metadata, and visible/hidden test cases.

---

## Screenshots

Screenshots below are captured from the running local application (`1440px` desktop width). Email addresses on the Dashboard and Profile screenshots are redacted for privacy.

### Landing Page
![CodeClimb Landing Page](docs/screenshots/01-landing-page.png)

### Login Page
![CodeClimb Login Page](docs/screenshots/02-login-page.png)

### Student Dashboard
![CodeClimb Student Dashboard](docs/screenshots/03-student-dashboard.png)

### Problems Catalog
![CodeClimb Problems Catalog](docs/screenshots/04-problems-page.png)

### Coding Workspace (Monaco Editor)
![CodeClimb Coding Workspace](docs/screenshots/05-coding-workspace.png)

### Submission History
![CodeClimb Submission History](docs/screenshots/06-submission-history.png)

### Student Profile
![CodeClimb Student Profile](docs/screenshots/07-student-profile.png)

> *Note: Screenshots represent the local UI and may predate minor spacing/control refinements (such as topic badges, catalog sort dropdown, and compact topic analytics). An `/admin` screenshot is not currently included in `docs/screenshots/`.*

---

## Features

### Student Features (Implemented)

#### Authentication & Authorization
- Student registration and login with BCrypt password hashing and an 8-character minimum password requirement (enforced on both backend DTO/service validation and frontend forms).
- Stateless **JWT** authentication (`Authorization: Bearer <token>`) stored strictly in React memory (`AuthContext`), never in `localStorage` or `sessionStorage`.
- `JwtService` enforces a minimum **32-byte** UTF-8 `JWT_SECRET` at startup.
- Role-based access control separating `ROLE_STUDENT` (`/api/student/**`) and `ROLE_ADMIN` (`/api/admin/**`).
- Protected frontend views (`ProtectedView` and `AdminRoute`) with centralized `401`/`403` JSON error handling.

#### Problems Catalog (`/problems`)
- Curated 25-problem bank paginated at 10 problems per page with a compact solved progress indicator.
- Case-insensitive search by **title**, **problem ID** (`#1` or `1`), **topic**, or **description**.
- Combined filters: **Difficulty** (All / Easy / Medium / Hard), **Topic** (12 canonical topics), and **Status** (All / Solved / Attempted / New).
- Sorting: Default (`ID: Low → High`), `ID: High → Low`, `Title: A–Z`, `Title: Z–A`, `Difficulty: Easy → Hard`, `Difficulty: Hard → Easy`, and `Status: New → Solved`.
- Active filter, sort, and page state persisted in URL query parameters (`q`, `difficulty`, `topic`, `status`, `sort`, `page`).
- Quick **Solve →** and **Details →** actions per card.

#### Coding Workspace (`/problems/:id/solve`)
- Embedded **Monaco Editor** (`codeclimb-midnight` theme) with language-specific starter templates and confirmed **Reset Code** (footer honestly reports `Starter template` vs. `Saved`).
- Per-student, per-problem, per-language draft persistence in `localStorage` (source code only; never tokens or passwords).
- Workspace header showing problem **topic** and current **Solved / Attempted / New** status.
- Resizable desktop split panes and mobile-friendly tab view (`Problem`, `Code`, `Output`) with **All problems**, **← Prev**, and **Next →** navigation.
- **Sample Test Cases** loaded from `GET /api/problems/{id}/samples` (visible samples only), **Use Sample Input** helper (handles `"No input"` placeholders cleanly as empty stdin), and **Run Samples** (`POST /api/problems/{id}/run-samples`, sequential execution, no submission row created).
- **Run Code** (`POST /api/execute` or `Ctrl+Enter`) with custom stdin, isolated from official submissions.
- **Submit** (`POST /api/submissions`) evaluating all visible and hidden test cases with safe failure diagnostics, peak memory (KB), and total runtime (ms).
- **Previous Submissions** tab inside the workspace with source viewer and explicit **Load in Editor** action (automatically resets left tab to `Description` when switching problems).
- Session-scoped in-memory request caching and deduplication for `GET /api/submissions` and `GET /api/problems/{id}` (cleared on login, logout, and `401` expiry; invalidated after successful submissions).

#### Student Dashboard & Topic-Wise Analytics (`/dashboard`)
- Live database-driven KPIs from `GET /api/student/dashboard-stats`: total problems, distinct solved problems, total/accepted/wrong-answer/other submissions, success rate, current consecutive-day streak, difficulty breakdown, and recent submissions.
- Compact **Topic-Wise Performance Analytics** covering all 12 canonical topics: available/attempted/solved counts, submission outcomes, acceptance rate, strength classification (`NOT_ATTEMPTED`, `INSUFFICIENT_DATA`, etc.), and honest weak-topic highlighting (unattempted topics are never flagged as weak).
- Integrated **Submission History** section with smooth scroll offset.

#### Submission History
- Search by problem title or ID, filter by verdict and language (case-insensitive), sort newest/oldest, paginate, and inspect submission details (problem difficulty/topic badges, verdict guidance, memory formatting, execution time, and source code copy).

#### Profile Management (`/profile`)
- Account overview, coding statistics, and compact topic-wise performance section.
- Editable `fullName` and `email` (`PUT /api/student/me`) with duplicate-email validation; `username` and `role` remain read-only.
- Secure password change (`PUT /api/student/me/password`) verified with BCrypt (8-character minimum).
- Profile photo upload, preview, save, cancel, and removal (JPEG/PNG/WEBP, 5 MB max) fetched via authenticated requests.

### Admin Features (Implemented)
- Role-restricted `/admin` console (`ROLE_ADMIN` required).
- Problem Management CRUD (`AdminProblemController`) with case-insensitive difficulty KPI counters and filters (Easy / Medium / Hard) and topic metadata.
- Per-problem Test Case Management CRUD (`AdminTestCaseController`) supporting both visible sample and hidden grading test cases, including empty `inputData` (`@NotNull` rather than `@NotBlank`) for problems like *Hello World*.
- Optional environment-driven initial administrator provisioning (`AdminProvisioningService` / `AdminUserInitializer`).

### Planned / Not Yet Implemented

The following items appear as illustrative roadmap previews in the UI or future enhancements and are **not** implemented:
- Competitive 1v1 coding battles
- Global leaderboards
- Personalized learning tracks
- API rate limiting / request throttling *(see [P1 production risk](#current-limitations--production-risks))*
- Cloud object storage for profile photos
- Persistent sessions / `HttpOnly` refresh tokens across browser reloads
- Server-side pagination and filtering for problems and submission history
- Live production deployment

---

## Problem Bank Overview

After Flyway migrations `V1`–`V8`, CodeClimb ships with **25 curated coding problems** and **122 verified test cases** (**48 visible sample**, **74 hidden**):

- **Difficulty distribution:** **10 Easy**, **10 Medium**, **5 Hard**
- **Topic coverage:** All **12 canonical topics** defined in `Problem.ALLOWED_TOPICS`

| Topic | Count | Problems |
|---|---|---|
| Fundamentals | 1 | #1 Hello World (Easy) |
| Mathematics | 4 | #2 Add Two Numbers (Easy), #3 Check Even or Odd (Easy), #4 Find the Largest of Three Numbers (Easy), #6 Palindrome Number (Easy) |
| Arrays | 3 | #12 Move Zeroes to End (Medium), #13 Maximum Subarray Sum (Medium), #21 Trapping Rain Water (Hard) |
| Strings | 3 | #5 Reverse a String (Easy), #7 Valid Palindrome (Easy), #16 Longest Substring Without Repeating Characters (Medium) |
| Hashing | 2 | #8 Valid Anagram (Easy), #11 Two Sum (Medium) |
| Searching | 2 | #9 Binary Search (Easy), #14 Find First and Last Position (Medium) |
| Sorting | 1 | #15 Merge Intervals (Medium) |
| Stacks & Queues | 2 | #10 Valid Parentheses (Easy), #17 Next Greater Element (Medium) |
| Recursion | 1 | #18 Subset Sum Exists (Medium) |
| Dynamic Programming | 3 | #19 Coin Change (Minimum Coins) (Medium), #22 Longest Increasing Subsequence (Hard), #23 Edit Distance (Hard) |
| Graphs | 2 | #24 Shortest Path in a Grid (Hard), #25 Course Schedule (Hard) |
| Matrices | 1 | #20 Spiral Matrix Traversal (Medium) |

An opt-in JUnit 5 verification runner (`ProblemBankVerificationTest`) with 25 Java reference solutions is included under `backend/src/test/java/com/codearena/verification/`.

---

## Supported Languages

CodeClimb executes code in **5 programming languages** via the hosted Judge0-compatible sandbox:

- **Java** (`Solution.java`)
- **Python 3** (`solution.py`)
- **C** (`solution.c`)
- **C++** (`solution.cpp`)
- **JavaScript** (`solution.js`)

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation), Maven Wrapper (`mvnw` / `mvnw.cmd`) |
| **Authentication** | Stateless JWT via JJWT 0.12.6, Spring Security, BCrypt |
| **Database & Migrations** | MySQL 9.3 (`mysql-connector-j`), Hibernate/JPA (`ddl-auto=none`), Flyway (`V1`–`V8`) |
| **Frontend** | React 19.3, Vite 8.3, Monaco Editor (`@monaco-editor/react` 4.7, `monaco-editor` 0.57), Oxlint 1.90 |
| **Code Execution** | Hosted Judge0-compatible API (OnlineCompiler.io) via Spring `RestClient` |
| **Testing** | JUnit 5, Spring Boot Test / MockMvc, Spring Security Test, Node.js built-in test runner (`node --test`) |

---

## Architecture Overview

```mermaid
flowchart LR
    Frontend["React 19 + Vite 8<br/>(localhost:5173)<br/>In-Memory JWT · Request Cache · Monaco"]
    API["REST API<br/>(JSON · Bearer JWT)"]
    Backend["Spring Boot 4.1.2<br/>(localhost:8080)<br/>SecurityConfig · Controllers · Services"]
    DB[("MySQL 9.3<br/>(localhost:3360/codearena)<br/>Flyway V1–V8 · 25 Problems")]
    Sandbox["Hosted Judge0-Compatible API<br/>(OnlineCompiler.io)<br/>Sandboxed Execution"]
    Storage[("Local Disk Storage<br/>Profile Photos<br/>(gitignored)")]

    Frontend --> API
    API --> Backend
    Backend -->|JDBC / JPA| DB
    Backend -->|HTTPS + API Key| Sandbox
    Backend -->|Validated Upload/Read| Storage
```

- **Backend layering:** Controllers (`com.codearena.controller`) handle HTTP contracts and validation; Services (`com.codearena.service`) encapsulate business rules, topic analytics, sample execution, and shared text normalization/truncation (`ExecutionTextUtils`); Repositories (`com.codearena.repository`) manage MySQL persistence; `HostedCodeExecutionClient` isolates upstream HTTP calls, timeout vs. network-error classification, and sanitized error messages.
- **Single CORS source:** `SecurityConfig` is the sole authoritative CORS configuration driven by `CORS_ALLOWED_ORIGINS` (comma-separated, validated non-empty, no wildcards with credentials, and HTTPS-only when `codeclimb.cors.require-https=true` in the `prod` profile).
- **Frontend state & caching:** `AuthContext` holds the JWT strictly in memory. `requestCache.js` deduplicates concurrent in-flight requests and caches `GET /api/submissions` and `GET /api/problems/{id}` per active session key, cleared immediately on login, logout, or `401`.
- **Execution safety:** Student code is never compiled or executed locally with `ProcessBuilder`; it is bounded by byte limits (64 KB source, 16 KB stdin, 64 KB output) and forwarded to the hosted Judge0-compatible API.

---

## Project Folder Structure

*(Local workspace folder is `CodeArena/`; the GitHub repository is **CodeClimb**.)*

```text
CodeArena/
├── .env.example                            # Placeholder env-var reference (no secrets)
├── .gitignore                              # Excludes secrets, .env, uploads, backups, build outputs
├── README.md                               # Project documentation
├── docs/
│   └── screenshots/                        # Local desktop UI screenshots (01–07)
├── backend/
│   ├── mvnw / mvnw.cmd                     # Maven wrapper scripts
│   ├── pom.xml                             # Spring Boot 4.1.2 / Java 21 configuration
│   └── src/
│       ├── main/
│       │   ├── java/com/codearena/
│       │   │   ├── client/                 # HostedCodeExecutionClient
│       │   │   ├── config/                 # AdminUserInitializer, AppConfig, WebConfig
│       │   │   ├── controller/             # 8 REST controllers
│       │   │   ├── dto/                    # Request & response DTOs
│       │   │   ├── entity/                 # User, Problem, ProblemDifficulty, TestCase, Submission
│       │   │   ├── exception/              # Domain exceptions & GlobalExceptionHandler
│       │   │   ├── repository/             # Spring Data JPA repositories
│       │   │   ├── security/               # SecurityConfig, JwtAuthenticationFilter
│       │   │   └── service/                # Business logic, JwtService, ExecutionTextUtils, etc.
│       │   └── resources/
│       │       ├── application.properties      # Local-dev defaults (no hardcoded secrets)
│       │       ├── application-prod.properties # Hardened production profile (env-var placeholders)
│       │       └── db/
│       │           ├── migration/          # Active Flyway migrations (V1–V8)
│       │           └── manual/             # Historical manual SQL copies (V2–V5)
│       └── test/
│           ├── java/com/codearena/         # Unit, controller, security & opt-in verification tests
│           └── resources/
│               └── problem-bank-solutions/ # 25 Java reference solutions for opt-in verification
└── frontend/
    ├── package.json                        # React 19, Vite 8, Monaco, Oxlint scripts
    ├── src/
    │   ├── App.jsx / App.css               # Routing, guards, Midnight Graphite design system
    │   ├── components/                     # Dashboard, Problems, CodingWorkspace, SubmissionHistory,
    │   │                                   # TopicPerformanceSection, WorkspacePreviousSubmissions, admin/
    │   ├── context/                        # AuthContext (in-memory JWT & session epoch)
    │   ├── hooks/                          # useProfilePhoto
    │   ├── pages/                          # Profile, AdminProblems
    │   ├── services/                       # api.js HTTP client
    │   └── utils/                          # auth, problemTopics, requestCache, submissionDisplay,
    │                                       # testCaseValidation, topicAnalytics, workspaceStorage
    └── test/                               # Pure Node unit tests (*.test.js)
```

---

## Local Setup (Windows)

### Prerequisites
- **JDK 21** (`java -version`)
- **Node.js 20+** and **npm** (`node -v`, `npm -v`)
- **MySQL Server 9.3** (configured on port `3360` by default; customizable via `DB_PORT`)
- **OnlineCompiler.io API key** (optional to boot, required for live Run Code / Run Samples / Submit)

### MySQL Setup & Migrations
1. Confirm the `MySQL93` Windows service is running on port `3360` (e.g., `Get-Service MySQL93`).
2. Default local JDBC settings connect to `jdbc:mysql://localhost:3360/codearena` with `createDatabaseIfNotExist=true` (override via `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`).
3. Flyway (`ddl-auto=none`, `baseline-on-migrate=false`) runs migrations from `backend/src/main/resources/db/migration/` on startup:
   - `V1__create_users_table.sql` — `users` table
   - `V2__add_profile_photo_path.sql` — profile photo path column
   - `V3__create_problems_table.sql` — `problems` table
   - `V4__seed_initial_problems.sql` — initial 5 problems
   - `V5__create_test_cases_and_submissions.sql` — `test_cases` and `submissions` tables
   - `V6__add_problem_topic.sql` — adds `topic VARCHAR(50)` and backfills existing problems
   - `V7__backfill_existing_problem_test_cases.sql` — reclassifies #4 & #5 to `EASY` and backfills 19 test cases (22 total for #1–#5)
   - `V8__seed_curated_problems_and_test_cases.sql` — seeds problems #6–#25 and 100 test cases (final total: 25 problems, 122 test cases)

---

## Backend Startup

Spring Boot does **not** load a root `.env` file automatically. Set required environment variables in your PowerShell session before running Maven:

```powershell
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<your-random-secret-at-least-32-bytes>"

# Optional — required only for live code execution
# $env:CODE_EXECUTION_API_KEY = "<your-hosted-execution-api-key>"

# Optional — initial admin seeding (leave unset to skip)
# $env:ADMIN_INITIAL_USERNAME = "<admin-username>"
# $env:ADMIN_INITIAL_EMAIL = "<admin-email>"
# $env:ADMIN_INITIAL_PASSWORD = "<admin-password-min-8-chars>"

cd backend
.\mvnw.cmd spring-boot:run
```

Backend starts on `http://localhost:8080` (configurable via `PORT`).

---

## Frontend Startup

In a separate PowerShell terminal:

```powershell
cd frontend
npm install
npm run dev
```

Frontend serves on `http://localhost:5173`. Set `VITE_API_BASE_URL` in `frontend/.env` or your shell environment if pointing at another backend URL.

---

## Environment Variables

See [.env.example](.env.example) for the complete placeholder template.

### Required (Backend Startup)
| Variable | Requirement | Purpose |
|---|---|---|
| `DB_PASSWORD` | Required (no default) | MySQL password for `DB_USERNAME`. |
| `JWT_SECRET` | Required (min 32 UTF-8 bytes) | Secret used to derive the HMAC-SHA256 JWT signing key. Blank or `< 32` bytes fails startup. |

### Backend — Database, Server & CORS
| Variable | Dev Default | Prod Profile | Purpose |
|---|---|---|---|
| `PORT` | `8080` | `8080` | HTTP server port |
| `DB_HOST` | `localhost` | **Required** | MySQL hostname |
| `DB_PORT` | `3360` | `3306` | MySQL port |
| `DB_NAME` | `codearena` | **Required** | Database name |
| `DB_USERNAME` | `root` | **Required** | MySQL username |
| `DB_CREATE_IF_NOT_EXIST` | `true` | `false` (fixed) | Auto-create DB in local dev only |
| `DB_USE_SSL` | `false` | `true` (`requireSSL=true`) | Enforce TLS to MySQL in prod |
| `DB_ALLOW_PUBLIC_KEY_RETRIEVAL` | `true` | `false` (fixed) | Disabled in prod for strict SSL |
| `JPA_SHOW_SQL` | `false` | `false` (fixed) | SQL statement logging |
| `JPA_FORMAT_SQL` | `false` | `false` (fixed) | Pretty-print SQL logs |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | **Required (`https://` only)** | Comma-separated trusted frontend origins (no wildcards) |

### Backend — Auth, Execution, Storage & Admin Seeding
| Variable | Default | Purpose |
|---|---|---|
| `JWT_EXPIRATION_MS` | `86400000` | Token lifetime in ms (24 hours) |
| `PROFILE_PHOTO_STORAGE_DIR` | `uploads/profile-photos` | Local upload directory (**required** persistent volume in prod) |
| `CODE_EXECUTION_API_URL` | `https://api.onlinecompiler.io/api/judge0` | Hosted Judge0-compatible endpoint |
| `CODE_EXECUTION_API_KEY` | *(empty in dev; **required** in prod)* | API key for live execution |
| `CODE_EXECUTION_CONNECT_TIMEOUT_SECONDS` | `5` | Upstream HTTP connect timeout |
| `CODE_EXECUTION_READ_TIMEOUT_SECONDS` | `15` | Upstream HTTP read timeout |
| `ADMIN_INITIAL_USERNAME` | *(empty)* | Optional initial admin username |
| `ADMIN_INITIAL_EMAIL` | *(empty)* | Optional initial admin email |
| `ADMIN_INITIAL_PASSWORD` | *(empty)* | Optional initial admin password (min 8 chars) |
| `ADMIN_INITIAL_FULL_NAME` | `CodeClimb Administrator` | Optional initial admin display name |

### Frontend
| Variable | Default | Purpose |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080` | Backend API base URL |

---

## Production Configuration Requirements

Activate the hardened production profile with `SPRING_PROFILES_ACTIVE=prod`. [application-prod.properties](backend/src/main/resources/application-prod.properties) contains **zero secrets** and enforces:

- Explicit `DB_HOST`, `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD` with `createDatabaseIfNotExist=false`, `useSSL=true`, `requireSSL=true`, and `allowPublicKeyRetrieval=false`.
- `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.show-sql=false`, `spring.jpa.properties.hibernate.format_sql=false`, and `spring.jpa.open-in-view=false`.
- Explicit `CORS_ALLOWED_ORIGINS` with `codeclimb.cors.require-https=true` (rejects `http://` and wildcard origins at startup).
- Explicit `JWT_SECRET` (minimum 32 UTF-8 bytes).
- Explicit `CODE_EXECUTION_API_KEY`.
- Explicit `PROFILE_PHOTO_STORAGE_DIR` pointing to durable persistent storage (note: local filesystem storage does not scale across ephemeral/multi-instance containers; plan object storage before horizontal scaling).
- Safe error responses: `server.error.include-stacktrace=never`, `server.error.include-message=never`, `server.error.include-binding-errors=never`.

---

## API Overview

Protected endpoints require `Authorization: Bearer <token>`.

| Area | Access | Endpoints |
|---|---|---|
| **Auth** | Public | `POST /api/auth/register`, `POST /api/auth/login` |
| **Student** | `ROLE_STUDENT` | `GET /api/student/me`, `PUT /api/student/me`, `PUT /api/student/me/password`, `GET /api/student/dashboard-stats`, `GET/POST/DELETE /api/student/me/photo` |
| **Problems** | Authenticated | `GET /api/problems`, `GET /api/problems/{id}`, `GET /api/problems/{id}/samples`, `POST /api/problems/{id}/run-samples` |
| **Execution** | Authenticated | `POST /api/execute` (custom stdin; never persisted) |
| **Submissions** | Authenticated | `GET /api/submissions`, `GET /api/submissions/{id}`, `POST /api/submissions` |
| **Admin** | `ROLE_ADMIN` | `GET /api/admin/me`, CRUD `/api/admin/problems`, CRUD `/api/admin/problems/{problemId}/test-cases` |

---

## Testing Commands

### Backend
From `backend/` (set a temporary 32+ byte `JWT_SECRET` in PowerShell for unit/security tests):

```powershell
# Run full clean test suite (requires DB_PASSWORD + live MySQL for CodearenaBackendApplicationTests.contextLoads)
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<test-secret-at-least-32-bytes>"
.\mvnw.cmd clean test

# Offline unit/controller/security suite without a live MySQL instance
$env:JWT_SECRET = "<test-secret-at-least-32-bytes>"
.\mvnw.cmd test '-Dtest=!CodearenaBackendApplicationTests'
```

*(Note: `ProblemBankVerificationTest` is opt-in/skipped by default because it executes all 25 reference solutions against the live hosted Judge0-compatible API.)*

### Frontend
From `frontend/`:

```powershell
npm test        # Node built-in test runner (node --test test/**/*.test.js)
npm run lint    # Oxlint
npm run build   # Vite production build
```

---

## Security Considerations

- **No hardcoded secrets:** `DB_PASSWORD` and `JWT_SECRET` have no fallback defaults in properties or Java code.
- **In-memory JWT handling:** Tokens are stored exclusively in React state and cleared on logout or `401` expiry; cached API responses are session-scoped and cleared simultaneously.
- **Minimum password & secret strength:** Passwords require at least 8 characters (BCrypt-hashed); `JWT_SECRET` requires at least 32 UTF-8 bytes.
- **Safe upstream error handling:** `HostedCodeExecutionClient` separates genuine timeouts from network/DNS/TLS errors and sanitizes client-facing `stderr` so API key names or raw HTTP 5xx internals are never leaked.
- **Hidden test-case protection:** Hidden test inputs, expected outputs, actual outputs, and stderr are strictly excluded from student-facing API responses and failure diagnostics.
- **Profile photo protection:** Validates JPEG/PNG/WEBP MIME/content and 5 MB limit, prevents path traversal, and serves images behind authentication.
- **Strict production CORS & SQL privacy:** Single authoritative `SecurityConfig` CORS source with HTTPS enforcement in `prod` and SQL logging disabled by default.

---

## Current Limitations & Production Risks

- **P1 — No API rate limiting:** Public auth endpoints (`/api/auth/**`) and authenticated execution/submission endpoints (`/api/execute`, `/api/problems/{id}/run-samples`, `/api/submissions`) do **not** currently implement application-level rate limiting or throttling. Only upstream provider HTTP `429` responses are handled gracefully. Add reverse-proxy or application-level rate limiting before public deployment.
- **P2 — Local filesystem profile-photo storage:** Uploaded avatars are stored on local disk (`PROFILE_PHOTO_STORAGE_DIR`); cloud object storage (e.g., S3/GCS) is recommended for durable, multi-instance production deployments.
- **P2 — In-memory session persistence:** Browser reloads clear the JWT and require signing in again until an `HttpOnly` refresh-token flow is designed.
- **Deployment status:** Not yet deployed. Live deployment requires provisioning managed secrets, TLS MySQL, HTTPS frontend/backend origins, rate limiting, durable photo storage, and monitoring/alerting.
- **Planned features not yet implemented:** Competitive battles, global leaderboards, learning tracks, and server-side catalog/submission pagination remain future work.
