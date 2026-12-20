# JobTrack – Smart Job Application Tracker

JobTrack is a full-stack web application that connects job seekers (**Students**) and hiring teams (**Recruiters**) in one role-separated workspace. Students can track job applications, browse published roles, apply, manage PDF resumes, and view scheduled interviews, while recruiters can post jobs, search and manage applicants, schedule interviews with email notifications, and track hiring analytics.

---

## Features

### Student Portal
- **Authentication & Recovery:** Registration, login, JWT session restoration, and single-use, time-limited forgot/reset password flow via email.
- **Application Tracking:** Full CRUD tracking of manual job applications with search and status filters persisted in MySQL.
- **Browse Jobs & Apply:** Search and filter `PUBLISHED` jobs by keyword, job type, and work mode, view details, and apply with duplicate-application protection.
- **Private PDF Resume Management:** Upload, replace, view (in-page preview), download, and delete PDF resumes (`<= 5 MB`).
- **Interviews:** Separate views for upcoming (`SCHEDULED`/`RESCHEDULED`) and completed/cancelled interviews, including mode, round, meeting link, location, and instructions.
- **Analytics & Profile:** Personal application metrics, monthly activity chart, status overview, and profile/settings management.

### Recruiter Portal
- **Authentication & Recovery:** Separate recruiter registration, login, role-scoped JWT session verification, API Health Check, and forgot/reset password flow.
- **Job Postings:** Create, edit, publish, close, and safely delete owned jobs (jobs with existing applicants are protected with HTTP `409` advising to close instead).
- **Applicant Management & Advanced Search:** View applicants for owned jobs, search by candidate name, email, or job title (case-insensitive partial match), filter by status, job posting, resume availability, and applied date range, clear filters, paginate results, and shortlist, move to interview, select, or reject candidates.
- **Secure Resume Viewing & Downloading:** Preview or download candidate PDFs exclusively for applications belonging to recruiter-owned jobs.
- **Interview Scheduling & Email Notifications:** Schedule, edit, reschedule, cancel, and complete interviews with multipart HTML + plain-text SMTP notifications (email failures never roll back saved interviews).
- **Analytics & Reports:** Live KPI summary (Total Jobs, Published Jobs, Total Applications, Shortlisted, Selected, Rejected, Interviews Scheduled), conversion rates, monthly trend chart (`6M`/`12M`), status distribution donut chart, and job posting report table.

---

## Screenshots

### Student Dashboard
![Student Dashboard](docs/screenshots/student-dashboard.jpg)

### Browse Jobs
![Browse Jobs](docs/screenshots/browse-jobs.jpg)

### My Applications
![My Applications](docs/screenshots/my-applications.jpg)

### Recruiter Dashboard
![Recruiter Dashboard](docs/screenshots/recruiter-dashboard.jpg)

### Recruiter Job Management
![Recruiter Job Management](docs/screenshots/recruiter-job-management.jpg)

---

## Architecture & Project Structure

JobTrack uses a decoupled React + Vite SPA frontend communicating over REST APIs with a stateless Spring Boot backend backed by MySQL. Role isolation (`STUDENT` vs `RECRUITER`) is enforced via HS256 JWT tokens and ownership-scoped JPA queries.

```text
JobTrack/
├── frontend/
│   ├── public/                  # Static public assets
│   ├── src/
│   │   ├── api/                 # Fetch-based REST API clients & token storage
│   │   ├── components/          # Reusable UI modals, tables, charts & navigation
│   │   ├── constants/           # Status, job, and interview option helpers
│   │   ├── pages/               # Student, Recruiter, and Auth views
│   │   ├── styles/              # Modular CSS stylesheets
│   │   ├── App.jsx              # Role-based routing & state orchestration
│   │   └── main.jsx             # React entry point
│   ├── .env.example             # Example frontend env variable names
│   ├── .gitignore
│   ├── index.html
│   ├── package.json
│   └── vite.config.js           # Vite dev server & /api proxy to port 8080
│
├── backend/
│   ├── docs/
│   │   └── MIGRATION_STUDENT_OWNERSHIP.sql  # Safe legacy row migration guide
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/jobtrack/backend/
│   │   │   │   ├── config/      # SecurityConfig & CorsConfig
│   │   │   │   ├── controller/  # REST controllers (Health, Auth, Jobs, Apps, Resume, Interviews, Analytics)
│   │   │   │   ├── dto/         # Request/Response Java records
│   │   │   │   ├── entity/      # JPA entities & enums
│   │   │   │   ├── exception/   # Custom exceptions & GlobalExceptionHandler
│   │   │   │   ├── repository/  # Spring Data JPA repositories
│   │   │   │   ├── security/    # HS256 JWT service, filter & handlers
│   │   │   │   ├── service/     # Business logic, storage & email services
│   │   │   │   └── JobTrackApplication.java
│   │   │   └── resources/
│   │   │       └── application.properties
│   │   └── test/                # Unit & MockMvc security/controller test suites
│   ├── .gitignore
│   └── pom.xml                  # Maven configuration (Java 21)
│
├── .gitignore
└── README.md
```

---

## Technology Stack

| Layer | Technology |
| --- | --- |
| Frontend | React 19, Vite, JavaScript (JSX), Modular CSS |
| Backend | Java 21, Spring Boot 3.5.16, Maven |
| Security | Spring Security, BCrypt Password Hashing, RFC 7519 HS256 JWT (JDK Crypto) |
| Database | MySQL 8, Spring Data JPA / Hibernate |
| Validation | Jakarta Bean Validation |
| Email | Spring Boot Mail (SMTP, HTML + plain-text fallback) |
| Testing | JUnit 5, Mockito, Spring MockMvc |

---

## Local Setup Instructions (Windows)

### Prerequisites
- **Java 21 (JDK)** with `JAVA_HOME` configured
- **Apache Maven 3.9+**
- **Node.js 18+** and **npm** (use `npm.cmd` in PowerShell if execution policy blocks `npm.ps1`)
- **MySQL 8.0** running locally on port `3306`

### 1. Configure Environment Variables (PowerShell Session)
Set your required environment variables locally without committing any values to Git:

```powershell
# Database
$env:DB_USERNAME="<your-mysql-username>"
$env:DB_PASSWORD="<your-mysql-password>"

# JWT (use a strong random secret of at least 32 characters)
$env:JWT_SECRET="<your-strong-random-secret>"

# Optional SMTP Email Notifications (keep MAIL_ENABLED=false if not testing email)
$env:MAIL_ENABLED="false"
$env:MAIL_HOST="<your-smtp-host>"
$env:MAIL_PORT="587"
$env:MAIL_USERNAME="<your-smtp-username>"
$env:MAIL_PASSWORD="<your-smtp-password-or-app-password>"
$env:MAIL_FROM="<your-sender-email>"

# Frontend URL used in password reset email links
$env:FRONTEND_BASE_URL="http://localhost:5173"
```

> **Note:** Hibernate creates `jobtrack_db` and required tables automatically during local development (`students`, `recruiters`, `jobs`, `job_applications`, `interviews`, `password_reset_tokens`). For existing databases created before student ownership was introduced, review `backend/docs/MIGRATION_STUDENT_OWNERSHIP.sql`.

### 2. Run the Backend (Spring Boot)
```powershell
cd backend
mvn spring-boot:run
```
Verify health (includes live database connectivity check; returns HTTP `200` when healthy or `503` when DB is unreachable):
```text
GET http://localhost:8080/api/health
```

### 3. Run the Frontend (React + Vite)
Open a second terminal:
```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```
Open `http://localhost:5173`. Vite proxies `/api/*` requests to `http://localhost:8080`.

*(For local Wi-Fi mobile testing of password reset emails, start Vite with `npm.cmd run dev -- --host` and set `FRONTEND_BASE_URL` to your laptop's LAN HTTP address on port `5173`.)*

---

## Environment Variable Reference (Names Only)

### Backend
| Variable Name | Purpose |
| --- | --- |
| `PORT` | Server port (defaults to `8080`) |
| `DB_URL` | MySQL JDBC connection URL |
| `DB_USERNAME` | MySQL database username |
| `DB_PASSWORD` | MySQL database password |
| `JWT_SECRET` | HS256 signing secret (`>= 32` bytes required for stable sessions) |
| `JWT_EXPIRATION_MS` | JWT lifetime in milliseconds |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins |
| `FRONTEND_BASE_URL` | Base URL used when building password reset email links |
| `RESUME_UPLOAD_DIR` | Filesystem directory for private PDF resume storage |
| `MAIL_ENABLED` | Enables outgoing SMTP emails when `true` |
| `MAIL_HOST` | SMTP server hostname |
| `MAIL_PORT` | SMTP server port |
| `MAIL_USERNAME` | SMTP account username |
| `MAIL_PASSWORD` | SMTP password or app-specific password |
| `MAIL_FROM` | Sender address for outgoing emails |
| `MAIL_SMTP_AUTH` | Enables SMTP authentication |
| `MAIL_SMTP_STARTTLS` | Enables STARTTLS encryption |
| `PASSWORD_RESET_EXPIRATION_MINUTES` | Lifetime of password reset tokens in minutes |
| `PASSWORD_RESET_COOLDOWN_SECONDS` | Per-account cooldown between reset email requests |
| `JPA_SHOW_SQL` | Enables Hibernate SQL logging when `true` (defaults to `false`) |
| `JPA_FORMAT_SQL` | Formats Hibernate SQL logs when `true` (defaults to `false`) |
| `APP_TIMEZONE` | Hibernate JDBC and Jackson timezone (defaults to `UTC`) |

### Frontend
| Variable Name | Purpose |
| --- | --- |
| `VITE_API_BASE_URL` | API base path/URL injected at build time (see `frontend/.env.example`) |

---

## Security Highlights

- **Password Security:** BCrypt hashing for all Student and Recruiter accounts; passwords and hashes are never returned in API responses or emailed.
- **Role-Based JWT Isolation:** Stateless HS256 JWTs with constant-time signature comparison and strict `ROLE_STUDENT` / `ROLE_RECRUITER` enforcement.
- **Strict Ownership Enforcement:** Recruiters can access only their own jobs, applicants, resumes, interviews, and analytics; students can access only their own applications, resume, and interviews. Job-linked application statuses cannot be modified by students.
- **Secure Password Reset:** 256-bit `SecureRandom` tokens stored only as SHA-256 hashes, 15-minute expiry, single-use invalidation, per-account cooldown, generic anti-enumeration responses, and strict portal binding.
- **Private Resume Storage:** Files stored outside public web directories under opaque UUID filenames with `.pdf` extension, MIME, size (`<= 5 MB`), and `%PDF-` magic-byte checks, path-traversal protection, `X-Content-Type-Options: nosniff`, `afterCommit()` old-file deletion, and rollback cleanup of failed uploads.
- **Safe Logging & Validation:** Generic `500` handler and mail services log only safe metadata (never passwords, JWTs, reset tokens, query strings, or SMTP credentials). Online interview links allow only `http://` and `https://` URLs.

---

## Test & Build Commands

### Backend Unit & MockMvc Tests
Run the non-database unit and MockMvc test suite:
```powershell
cd backend
mvn test "-Dtest=!JobTrackApplicationTests"
```
To run the full test suite including the `@SpringBootTest` context load test, ensure MySQL is running and `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` are set, then run:
```powershell
cd backend
mvn test
```

### Frontend Production Build
```powershell
cd frontend
npm.cmd run build
```
Production output is written to `frontend/dist/`.

---

## Production Deployment Notes

When hosting React, Spring Boot, and MySQL separately:
- **Stable `JWT_SECRET`:** Always configure a persistent, cryptographically strong `JWT_SECRET` (`>= 32` bytes). Without it, an ephemeral key is generated on every restart and all active user sessions expire immediately.
- **Persistent Resume Storage:** Container filesystems are ephemeral and not shared across replicas. Set `RESUME_UPLOAD_DIR` to an absolute path on a **persistent mounted volume** (single instance, backed up alongside MySQL) or migrate storage to private S3-compatible object storage before scaling horizontally.
- **Database Security & Migrations:** Use a dedicated least-privilege MySQL user, enforce TLS in `DB_URL`, disable `JPA_SHOW_SQL` (already `false` by default), and switch Hibernate `ddl-auto` to `validate` once schema creation/migrations are verified.
- **Frontend & CORS Alignment:** Build the frontend with `VITE_API_BASE_URL` pointing to your HTTPS backend API (including `/api`), and configure `CORS_ALLOWED_ORIGINS` and `FRONTEND_BASE_URL` to your exact HTTPS frontend origin (no trailing slash).
- **Timezone Consistency:** Set `TZ=UTC` (or JVM `-Duser.timezone=UTC`) on the backend host to align entity timestamps with `APP_TIMEZONE=UTC` and JDBC UTC settings.
- **Transactional Email & Rate Limiting:** Consider a transactional SMTP provider for production email reliability, and configure reverse-proxy/WAF rate limiting on public authentication endpoints.
