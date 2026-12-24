# CodeClimb

![Java 21](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot 4.1.2](https://img.shields.io/badge/Spring%20Boot-4.1.2-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React 19.3](https://img.shields.io/badge/React-19.3-61DAFB?style=flat-square&logo=react&logoColor=111318)
![Vite 8.3](https://img.shields.io/badge/Vite-8.3-646CFF?style=flat-square&logo=vite&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-Database-4479A1?style=flat-square&logo=mysql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-Wrapper-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT%20%28JJWT%200.12.6%29-000000?style=flat-square&logo=jsonwebtokens&logoColor=white)

CodeClimb is a full-stack coding practice platform built with **Java 21**, **Spring Boot**, **React**, **Vite**, and **MySQL**. Students can register and sign in, browse algorithmic problems, write and execute code in a browser-based Monaco editor against a hosted Judge0-compatible sandbox, submit solutions for automated test-case evaluation, and track their progress on a real-time analytics dashboard and profile page. Administrators can manage problems and visible/hidden test cases through a role-protected management interface.

---

## Table of Contents

- [Problem It Solves](#problem-it-solves)
- [Screenshots](#screenshots)
- [Features](#features)
- [Technology Stack](#technology-stack)
- [Architecture Overview](#architecture-overview)
- [Project Folder Structure](#project-folder-structure)
- [Prerequisites](#prerequisites)
- [Database Setup](#database-setup)
- [Backend Setup and Execution](#backend-setup-and-execution)
- [Frontend Setup and Execution](#frontend-setup-and-execution)
- [Environment Variables](#environment-variables)
- [API Overview](#api-overview)
- [Testing Instructions](#testing-instructions)
- [Security Considerations](#security-considerations)
- [Current Limitations & Future Improvements](#current-limitations--future-improvements)

---

## Problem It Solves

Learners preparing for programming assessments and technical interviews often juggle separate tools for reading problem statements, writing code, testing edge cases, and tracking solved progress. CodeClimb brings those workflows together in one structured application with:

- Clear problem discovery, difficulty filtering, and per-student solved/attempted status tracking.
- A sandboxed code execution flow (`Run Code`) separate from official test-case grading (`Submit`).
- Automated hidden and visible test-case evaluation with peak memory and execution-time metrics.
- Role-separated administration so instructors/admins can maintain problems and test cases without exposing hidden test data to students.

---

## Screenshots

All screenshots below are captured from the running local application (`1440px` desktop width). Email addresses on the Dashboard and Profile screenshots have been redacted for privacy.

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

> *Note: An admin panel (`/admin`) screenshot is not currently included in `docs/screenshots/`. Admin functionality is implemented and documented under [Features](#features) and [API Overview](#api-overview).*

---

## Features

### Implemented Features

#### Authentication & Authorization
- Student registration and login with BCrypt password hashing.
- Stateless **JWT** authentication (`Authorization: Bearer <token>`) signed with HMAC-SHA256.
- Role-based access control separating `STUDENT` (`/api/student/**`) and `ADMIN` (`/api/admin/**`) endpoints.
- Optional environment-driven initial administrator provisioning (`AdminUserInitializer`).
- Protected frontend routes (`ProtectedView` and `AdminRoute`).

#### Student Dashboard
- Real database-driven KPIs fetched from `GET /api/student/dashboard-stats`:
  - Total available problems and distinct solved problems.
  - Total, accepted, wrong-answer, and other error submissions (excluding `PENDING`/`RUNNING` from error counts and success-rate denominator).
  - Overall submission success rate and current consecutive-day learning streak.
  - Difficulty-wise solved breakdown (Easy, Medium, Hard).
  - Recent submission timeline.
- Loading, error, retry, and empty states.

#### Problems Catalog
- Paginated problem listing with search and difficulty filtering (Easy, Medium, Hard).
- Per-student status badges derived from submission history: **Solved**, **Attempted**, and **New**.
- Problem details view with full description and navigation to the coding workspace.

#### Coding Workspace
- Embedded **Monaco Editor** supporting **Java**, **Python**, **C**, **C++**, and **JavaScript**.
- Language-specific starter templates and **Reset Code** with confirmation.
- Per-student, per-problem, per-language draft persistence in `localStorage` (source code only; never JWTs or passwords).
- Previous / Next problem navigation without leaking stale execution or submission results.
- Separate **Run Code** (`POST /api/execute` with custom stdin; never recorded as a submission) and **Submit** (`POST /api/submissions` against visible and hidden test cases).
- Peak memory (KB) tracking across executed test cases and clear handling when a problem has no configured test cases.

#### Submission History
- Student-scoped submission history with problem title/ID search, verdict filter, language filter, newest/oldest sorting, and pagination.
- Individual submission details modal with execution time, memory usage, and status details.

#### Student Profile
- Dedicated `/profile` page displaying account details, coding statistics, and registration date.
- Editable `fullName` and `email` (`PUT /api/student/me`) with duplicate-email validation; `username` and `role` remain read-only.
- Secure password change (`PUT /api/student/me/password`) verified with BCrypt.
- Profile photo upload, preview, save, cancel, and removal (JPEG/PNG/WEBP, 5 MB limit) with authenticated fetching and safe missing-file/oversized-upload error handling.

#### Admin Management
- Role-restricted `/admin` interface for creating, updating, and deleting problems (`AdminProblemController`).
- Full test-case CRUD per problem (`AdminTestCaseController`), including visible and hidden test cases.

### Planned / Not Yet Implemented

The following concepts appear as illustrative preview items on the landing page or roadmap and are **not** currently implemented:
- AI coding assistance
- Competitive 1v1 coding battles
- Global leaderboards
- Personalized learning tracks
- Server-side pagination and filtering for problems and submission history
- Refresh-token / persistent session support across browser reloads
- Environment-variable-driven CORS origin configuration

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation), Maven Wrapper (`mvnw` / `mvnw.cmd`) |
| **Authentication** | Stateless JWT via JJWT 0.12.6 (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`), Spring Security, BCrypt |
| **Database & Migrations** | MySQL (`mysql-connector-j`), Hibernate/JPA (`ddl-auto=none`), Flyway (`V1`–`V5`) |
| **Frontend** | React 19.3, Vite 8.3, Monaco Editor (`@monaco-editor/react` 4.7, `monaco-editor` 0.57), Oxlint 1.90 |
| **Code Execution** | Hosted Judge0-compatible API (OnlineCompiler.io) via Spring `RestClient` |
| **Testing** | JUnit 5, Spring Boot Test / MockMvc, Spring Security Test, Node.js built-in test runner (`node --test`) |

---

## Architecture Overview

```mermaid
flowchart LR
    Frontend["React + Vite Frontend<br/>(localhost:5173)<br/>In-Memory JWT · Monaco Editor"]
    API["REST API<br/>(JSON · Bearer JWT)"]
    Backend["Spring Boot 4.1.2 Backend<br/>(localhost:8080)<br/>Spring Security · JWT Filter · Services"]
    DB[("MySQL Database<br/>(localhost:3360/codearena)<br/>Flyway V1–V5")]
    Sandbox["Hosted Judge0-Compatible API<br/>(OnlineCompiler.io)<br/>Sandboxed Execution"]
    Storage[("Local Disk Storage<br/>Profile Photos<br/>(gitignored)")]

    Frontend --> API
    API --> Backend
    Backend -->|JDBC / JPA| DB
    Backend -->|HTTPS + API Key| Sandbox
    Backend -->|Validated Upload/Read| Storage
```

- **Authentication flow:** Login returns a signed JWT which the React app stores strictly in memory inside `AuthContext`. Every protected API request attaches `Authorization: Bearer <token>` via `frontend/src/services/api.js`.
- **Execution boundary:** Student source code is never compiled or executed locally with `ProcessBuilder`; it is validated for language and byte limits and forwarded to the configured hosted Judge0-compatible API.
- **Data isolation:** Student-scoped endpoints derive user identity exclusively from Spring Security's `Authentication` object — never from client-supplied user IDs or usernames.

---

## Project Folder Structure

*(Local workspace root folder is `CodeArena/`; the GitHub repository and application name is **CodeClimb**.)*

```text
CodeArena/
├── .env.example                    # Placeholder reference for environment variables
├── .gitignore                      # Root exclusions (secrets, uploads, IDE, unrelated folders)
├── README.md                       # Project documentation
├── docs/
│   └── screenshots/                # Verified UI screenshots (01–07) used in this README
├── backend/
│   ├── mvnw / mvnw.cmd             # Maven wrapper scripts
│   ├── pom.xml                     # Spring Boot 4.1.2 / Java 21 dependencies
│   ├── .gitignore
│   └── src/
│       ├── main/
│       │   ├── java/com/codearena/
│       │   │   ├── client/         # HostedCodeExecutionClient
│       │   │   ├── config/         # AdminUserInitializer, AppConfig, WebConfig
│       │   │   ├── controller/     # 8 REST controllers (auth, student, problem, execute, submission, admin)
│       │   │   ├── dto/            # Request and response DTOs
│       │   │   ├── entity/         # User, Problem, ProblemDifficulty, TestCase, Submission
│       │   │   ├── exception/      # Domain exceptions and GlobalExceptionHandler
│       │   │   ├── repository/     # Spring Data JPA repositories
│       │   │   ├── security/       # SecurityConfig, JwtAuthenticationFilter
│       │   │   └── service/        # Business logic and JwtService
│       │   └── resources/
│       │       ├── application.properties
│       │       └── db/
│       │           ├── migration/  # Active Flyway migrations (V1–V5)
│       │           └── manual/     # Historical manual SQL copies matching V2–V5
│       └── test/
│           └── java/com/codearena/ # Unit, controller, and security tests
└── frontend/
    ├── package.json                # React 19 + Vite 8 + Monaco + Oxlint scripts
    ├── .gitignore
    ├── src/
    │   ├── App.jsx / App.css       # View routing, route guards, Midnight Graphite styles
    │   ├── components/             # Dashboard, Problems, CodingWorkspace, SubmissionHistory, Auth, admin/
    │   ├── context/                # AuthContext (in-memory JWT state)
    │   ├── hooks/                  # useProfilePhoto
    │   ├── pages/                  # Profile, AdminProblems
    │   ├── services/               # api.js HTTP client
    │   └── utils/                  # auth.js role helpers
    └── test/                       # Node test suite (*.test.js)
```

---

## Prerequisites

- **Java Development Kit (JDK):** Java 21
- **Node.js & npm:** Node.js version compatible with Vite 8 and `node --test` (Node 20+ recommended)
- **MySQL Server:** Running locally (default configured port: `3360`, customizable via `DB_PORT`)
- **Hosted Code Execution API Key:** Required from OnlineCompiler.io (or compatible Judge0 endpoint) for live **Run Code** and **Submit** evaluation

---

## Database Setup

CodeClimb uses **Flyway** (`spring.jpa.hibernate.ddl-auto=none`) to manage its MySQL schema automatically on backend startup.

1. Ensure your MySQL server is running (default local setup: `localhost:3360`).
2. The JDBC URL includes `createDatabaseIfNotExist=true`, so the `codearena` database is created automatically if the configured MySQL user has permission (or create it manually: `CREATE DATABASE codearena;`).
3. Flyway applies migrations from `backend/src/main/resources/db/migration/` (`baseline-on-migrate=false`, `baseline-version=5`):
   - `V1__create_users_table.sql` — `users` table
   - `V2__add_profile_photo_path.sql` — adds `profile_photo_path` column to `users`
   - `V3__create_problems_table.sql` — `problems` table
   - `V4__seed_initial_problems.sql` — initial seed problems (5 problems)
   - `V5__create_test_cases_and_submissions.sql` — `test_cases` and `submissions` tables

---

## Backend Setup and Execution

Spring Boot requires `DB_PASSWORD` and `JWT_SECRET` to be provided as OS/process environment variables (it does **not** automatically load a root `.env` file).

**Windows PowerShell:**

```powershell
# Required
$env:DB_PASSWORD = "<your-local-mysql-password>"
$env:JWT_SECRET = "<your-strong-random-jwt-secret>"

# Optional — required only for live code execution
# $env:CODE_EXECUTION_API_KEY = "<your-hosted-execution-api-key>"

# Optional — initial admin account provisioning (leave unset to skip)
# $env:ADMIN_INITIAL_USERNAME = "<admin-username>"
# $env:ADMIN_INITIAL_EMAIL = "<admin-email>"
# $env:ADMIN_INITIAL_PASSWORD = "<admin-password>"

cd backend
.\mvnw.cmd spring-boot:run
```

**macOS / Linux (bash):**

```bash
export DB_PASSWORD="<your-local-mysql-password>"
export JWT_SECRET="<your-strong-random-jwt-secret>"

# Optional — required only for live code execution
# export CODE_EXECUTION_API_KEY="<your-hosted-execution-api-key>"

cd backend
./mvnw spring-boot:run
```

The backend listens on `http://localhost:8080` by default (configurable via `PORT`).

---

## Frontend Setup and Execution

Open a separate terminal:

```bash
cd frontend
npm install
npm run dev
```

Vite serves the frontend on `http://localhost:5173` by default.

To point the frontend at a different backend URL, set `VITE_API_BASE_URL` in `frontend/.env` or your shell environment before running `npm run dev` / `npm run build`.

---

## Environment Variables

See [.env.example](.env.example) for the complete placeholder reference. Spring Boot does **not** load a root `.env` file automatically; export backend variables in your shell or OS environment. Vite reads `.env` files located inside `frontend/` (exposing only `VITE_*` variables).

### Required (Backend Startup)
| Variable | Purpose |
|---|---|
| `DB_PASSWORD` | MySQL password for `DB_USERNAME`. No default fallback. |
| `JWT_SECRET` | Strong random secret used to sign JWTs (32+ random characters recommended). No default fallback; blank values are rejected at startup. |

### Optional (Backend)
| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | Backend HTTP port |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3360` | MySQL port |
| `DB_NAME` | `codearena` | MySQL database name |
| `DB_USERNAME` | `root` | MySQL username |
| `JWT_EXPIRATION_MS` | `86400000` | JWT expiration lifetime in milliseconds (24 hours) |
| `PROFILE_PHOTO_STORAGE_DIR` | `uploads/profile-photos` | Local directory for student profile photos |
| `CODE_EXECUTION_API_URL` | `https://api.onlinecompiler.io/api/judge0` | Hosted Judge0-compatible API base URL |
| `CODE_EXECUTION_API_KEY` | *(empty)* | API key required for live hosted code execution |
| `CODE_EXECUTION_CONNECT_TIMEOUT_SECONDS` | `5` | Execution HTTP connect timeout |
| `CODE_EXECUTION_READ_TIMEOUT_SECONDS` | `15` | Execution HTTP read timeout |
| `ADMIN_INITIAL_USERNAME` | *(empty)* | Initial admin username (provisioning skipped when blank or an admin already exists) |
| `ADMIN_INITIAL_EMAIL` | *(empty)* | Initial admin email |
| `ADMIN_INITIAL_PASSWORD` | *(empty)* | Initial admin password (min 8 characters) |
| `ADMIN_INITIAL_FULL_NAME` | `CodeClimb Administrator` | Initial admin display name |

### Optional (Frontend)
| Variable | Default | Purpose |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080` | Backend base URL used by the React API client |

---

## API Overview

All protected endpoints require `Authorization: Bearer <token>`.

### Authentication (`/api/auth` — Public)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Register a new student account |
| `POST` | `/api/auth/login` | Authenticate and receive a signed JWT |

### Student Profile & Dashboard (`/api/student` — `ROLE_STUDENT`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/student/me` | Get authenticated student profile |
| `PUT` | `/api/student/me` | Update `fullName` and `email` |
| `PUT` | `/api/student/me/password` | Change password (verifies current password with BCrypt) |
| `GET` | `/api/student/dashboard-stats` | Retrieve student dashboard statistics and recent submissions |
| `GET` | `/api/student/me/photo` | Fetch authenticated student's profile photo |
| `POST` | `/api/student/me/photo` | Upload/replace profile photo (`multipart/form-data`, max 5 MB) |
| `DELETE` | `/api/student/me/photo` | Remove profile photo |

### Problems (`/api/problems` — Authenticated)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/problems` | List available problems |
| `GET` | `/api/problems/{id}` | Get problem details (hidden test cases are never exposed) |

### Code Execution (`/api/execute` — Authenticated)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/execute` | Execute code against custom stdin via the hosted sandbox (not saved as a submission) |

### Submissions (`/api/submissions` — Authenticated)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/submissions` | List submissions belonging to the authenticated student |
| `GET` | `/api/submissions/{id}` | Get submission details (ownership-checked) |
| `POST` | `/api/submissions` | Submit code for evaluation against the problem's test cases |

### Administration (`/api/admin` — `ROLE_ADMIN`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/admin/me` | Verify admin session and identity |
| `GET` | `/api/admin/problems` | List all problems |
| `GET` | `/api/admin/problems/{id}` | Get a problem by ID |
| `POST` | `/api/admin/problems` | Create a new problem |
| `PUT` | `/api/admin/problems/{id}` | Update an existing problem |
| `DELETE` | `/api/admin/problems/{id}` | Delete a problem |
| `GET` | `/api/admin/problems/{problemId}/test-cases` | List test cases for a problem |
| `GET` | `/api/admin/problems/{problemId}/test-cases/{testCaseId}` | Get a single test case |
| `POST` | `/api/admin/problems/{problemId}/test-cases` | Create a test case (visible or hidden) |
| `PUT` | `/api/admin/problems/{problemId}/test-cases/{testCaseId}` | Update a test case |
| `DELETE` | `/api/admin/problems/{problemId}/test-cases/{testCaseId}` | Delete a test case |

---

## Testing Instructions

### Backend
From `backend/`:

```powershell
# Windows PowerShell — run unit, controller, and security tests
.\mvnw.cmd test '-Dtest=!CodearenaBackendApplicationTests'
```

```bash
# macOS / Linux
./mvnw test '-Dtest=!CodearenaBackendApplicationTests'
```

*(Note: `CodearenaBackendApplicationTests` is excluded in offline/unit runs because it boots the full Spring context against a live MySQL instance and requires `DB_PASSWORD` and `JWT_SECRET`.)*

### Frontend
From `frontend/`:

```bash
npm run lint    # Run Oxlint
npm test      # Run Node unit tests
npm run build   # Production Vite build
```

---

## Security Considerations

- **In-memory JWT storage:** JWTs are held exclusively in React state (`AuthContext`) and are never persisted to `localStorage` or `sessionStorage`. Refreshing the browser clears the session and requires signing in again.
- **No hardcoded secrets:** `DB_PASSWORD` and `JWT_SECRET` have no default fallbacks in `application.properties` or `JwtService`. A null or blank `JWT_SECRET` is rejected during service construction.
- **Password handling:** Passwords are hashed with BCrypt; hashes and plaintext passwords are never returned in API responses or stored in browser storage.
- **Authorization & isolation:** `/api/student/**` requires `ROLE_STUDENT`, `/api/admin/**` requires `ROLE_ADMIN`, and user identity is always taken from Spring Security's `Authentication` principal.
- **Sandboxed execution:** Student code runs strictly on the hosted Judge0-compatible API with language whitelisting and byte limits on source code (64 KB) and stdin (16 KB), with no local `ProcessBuilder` fallback.
- **Hidden test-case protection:** Hidden test-case inputs and expected outputs are excluded from student-facing problem and submission responses.
- **Profile photo protection:** Uploads validate file type (JPEG, PNG, WEBP) and size (5 MB), guard against path traversal, and return safe HTTP `404`/`413` responses without exposing server filesystem paths.

---

## Current Limitations & Future Improvements

- **Session persistence on refresh:** Because JWTs are stored strictly in memory, reloading the page signs the user out. A future enhancement could evaluate `HttpOnly` refresh cookies.
- **Hosted execution dependency:** Live `Run Code` and `Submit` evaluation require a valid `CODE_EXECUTION_API_KEY`; without it, execution calls cannot complete.
- **CORS configuration:** Allowed origin (`http://localhost:5173`) is currently hardcoded in `SecurityConfig.java` and `WebConfig.java` rather than driven by an environment variable.
- **Unimplemented preview features:** AI assistance, competitive coding battles, global leaderboards, and personalized learning tracks are not yet implemented and remain future work.
- **Server-side pagination & filtering:** Problem catalog and submission history filtering, sorting, and pagination are currently handled on the client from fetched lists.
- **Manual SQL directory:** `backend/src/main/resources/db/manual/` contains historical SQL copies matching Flyway migrations `V2`–`V5`; Flyway reads only from `db/migration/`.
- **Production deployment:** This repository is configured for local development. Deploying publicly requires environment-managed secrets, HTTPS, configurable CORS origins, persistent photo storage (or object storage), and production logging/monitoring settings.
