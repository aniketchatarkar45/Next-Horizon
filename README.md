# Next Horizon

**"Discover Your Skills, Overcome Your Gaps, and Build a Better Future."**

Next Horizon is a full-stack **Job Readiness and Skill Gap Analyzer** built strictly on a **single-backend, single-database architecture**:

- **Frontend:** React 19 + Vite 8 + Bootstrap 5 + React Router 7 + Chart.js + Fetch API (Warm Editorial CSS)
- **Backend:** Java 25 + Servlet 4.0 (`javax.servlet`, Apache Tomcat 9 compatible) + JDBC (`PreparedStatement`, Oracle UCP, transactions) + Gson + jBCrypt + Maven WAR
- **Database:** Oracle AI Database 26ai Free (Oracle SQL + normalized `NH_*` schema + sequences + constraints + indexes)
- **Verified Oracle JDBC Driver:** `com.oracle.database.jdbc:ojdbc17` via BOM `com.oracle.database.jdbc:ojdbc-bom:23.26.4.0.0` (with Oracle UCP `com.oracle.database.ha:ucp`). There is no `ojdbc25`; `ojdbc17` is the official Oracle driver supporting JDK 17/21/25 and Oracle AI Database 26ai Free.

There is **no** Node.js/Express backend, **no** Drizzle ORM, **no** PostgreSQL/Cloud SQL, **no** Firebase, **no** Spring Boot, **no** Tailwind CSS, and **no** mock database/localStorage persistence.

---

## Single-Stack Deployment Architecture

```text
Browser (React SPA + Bootstrap 5 + Chart.js)
   │  HTTP / JSON + HttpSession cookie (NH_SESSIONID) + X-CSRF-Token
   ▼
Apache Tomcat 9 (next-horizon.war / ROOT.war)
   ├─ SpaFallbackFilter  ── forwards React Router paths to /index.html
   ├─ SecurityHeadersFilter, AuthFilter, AdminFilter
   └─ Java 25 Servlet 4.0 REST APIs (/api/*) → Services → JDBC DAOs (Oracle UCP)
         │
         ▼
Oracle AI Database 26ai Free (27 NH_* tables incl. NH_SYSTEM_BOOTSTRAP, constraints, indexes, sequences)
```

---

## Complete 18-Module Checklist

| # | Module | Frontend Route | Java Servlet Endpoint(s) | Primary Oracle Table(s) |
|---|--------|----------------|--------------------------|-------------------------|
| 1 | Authentication & First-Admin Setup | `/login`, `/register`, `/forgot-password`, `/setup-admin` | `/api/auth/*` | `NH_USERS`, `NH_PASSWORD_RESETS`, `NH_SYSTEM_BOOTSTRAP` |
| 2 | User Profile & Academics | `/profile` | `/api/profile` | `NH_USER_PROFILES` |
| 3 | Job Role Explorer & Versioning | `/roles`, `/roles/:roleId` | `/api/roles`, `/api/roles/*` | `NH_JOB_ROLES`, `NH_JOB_ROLE_VERSIONS`, `NH_ROLE_SKILL_MAPPINGS` |
| 4 | Skills Catalog & Self-Claims | `/skills` | `/api/skills`, `/api/skills/claimed` | `NH_SKILL_CATEGORIES`, `NH_SKILLS`, `NH_USER_CLAIMED_SKILLS` |
| 5 | MCQ Skill Assessments | `/assessments` | `/api/assessments/*` | `NH_ASSESSMENTS`, `NH_MCQ_QUESTIONS`, `NH_MCQ_OPTIONS`, `NH_ASSESSMENT_ATTEMPTS`, `NH_ASSESSMENT_ANSWERS`, `NH_USER_ASSESSED_SKILLS` |
| 6 | Interview Preparation Bank | `/interviews` | `/api/assessments/interviews` | `NH_INTERVIEW_QUESTIONS` |
| 7 | Skill Gap & Priority Analyzer | `/gap-analysis` | `/api/analysis/gap`, `/api/analysis/priority` | `NH_ROLE_SKILL_MAPPINGS`, `NH_USER_ASSESSED_SKILLS`, `NH_SKILL_EVIDENCE` |
| 8 | Personalized Learning Roadmaps | `/roadmaps` | `/api/roadmaps`, `/api/roadmaps/*` | `NH_ROADMAPS`, `NH_ROADMAP_TASKS` |
| 9 | Curated Learning Resources | `/resources` | `/api/resources` | `NH_LEARNING_RESOURCES` |
| 10 | Skill Evidence Submissions | `/evidence` | `/api/evidence`, `/api/evidence/*` | `NH_SKILL_EVIDENCE` |
| 11 | Skill Reality Check | `/reality-check` | `/api/analysis/reality-check` | `NH_USER_CLAIMED_SKILLS`, `NH_USER_ASSESSED_SKILLS`, `NH_SKILL_EVIDENCE` |
| 12 | Rule-Based JD Skill Extractor | `/jd-extractor` | `/api/jd`, `/api/jd/extract`, `/api/jd/save` | `NH_SKILL_ALIASES`, `NH_JD_ANALYSES` |
| 13 | Career Readiness Simulator | `/readiness` | `/api/analysis/readiness`, `/api/analysis/snapshots` | `NH_READINESS_SNAPSHOTS` |
| 14 | Skill Dependency Map | `/dependencies` | `/api/skills/dependencies` | `NH_SKILL_DEPENDENCIES` |
| 15 | Job Applications Tracker | `/applications` | `/api/applications`, `/api/applications/*` | `NH_JOB_APPLICATIONS` |
| 16 | Application Pattern Insights | `/application-insights` | `/api/applications/insights` | `NH_JOB_APPLICATIONS` |
| 17 | Historical Progress Analytics | `/progress` | `/api/analysis/progress` | `NH_READINESS_SNAPSHOTS`, `NH_ASSESSMENT_ATTEMPTS`, `NH_ROADMAPS`, `NH_JOB_APPLICATIONS` |
| 18 | Administration Console | `/admin` | `/api/admin/*` | All catalog tables + `NH_AUDIT_LOGS` |

---

## Core Business Rules & Security Safeguards

- **Gap Formula:** `G = max(0, R - U)`. Active requirements exclude `R = 0`. If total active weight equals `0`, the analyzer explicitly reports **No Active Requirements**.
- **Unassessed vs. Confirmed Zero:** Missing assessment records remain `null` (`Unassessed`) and are never silently treated as `0`.
- **Verification Integrity:** Self-claimed skills never count as verified or toward readiness. Only `APPROVED` evidence elevates a skill to verified status.
- **Rule-Based JD Extractor:** Uses deterministic keyword and alias dictionary matching against `NH_SKILL_ALIASES`. No AI/LLM calls are made.
- **First-Admin Security:** Public `/register` hardcodes `ROLE = 'USER'`. First-admin setup (`/setup-admin`) requires `admin.bootstrap.token` in external `db.properties` (`-Dnh.config.path`) and locks the singleton row `NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID = 1) FOR UPDATE` so concurrent requests cannot create multiple initial admins.
- **SMTP Password Recovery:** Configurable SMTP delivery via Jakarta Mail 1.6.7 (`smtp.*` properties in `db.properties`). Reset tokens are stored strictly as SHA-256 hashes and are never logged or returned in API responses. When SMTP is unconfigured, the API returns a safe HTTP `503` message.
- **Answer-Key Protection:** Correct MCQ flags (`IS_CORRECT`) are never sent to the client during an active attempt; grading runs transactionally on the server.
- **Password & Session Security:** BCrypt password hashing (`jbcrypt:0.4`), `HttpOnly` `NH_SESSIONID` cookie, in-memory `X-CSRF-Token` validation for state-changing requests, and parameterized `PreparedStatement` queries everywhere.

---

## Honest Verification Status

| Area | Status in AI Studio Linux Container |
|------|-------------------------------------|
| React / Vite / TypeScript / Bootstrap 5 / Chart.js frontend | Built & linted via Vite/ESLint (`compile_applet` + `lint_applet`) |
| Java 25 / Servlet 4.0 / JDBC backend source (`/src/main/java/`) | Source-complete; requires local JDK 25 + Maven (`mvn clean package`) |
| JUnit 5 unit tests (`/src/test/java/`) | Source-complete; requires local `mvn test` |
| Oracle AI Database 26ai Free SQL scripts (`/database/oracle/`) | Source-complete; requires local Oracle 26ai Free execution |
| Apache Tomcat 9 WAR runtime deployment | Ready for local deployment; see `docs/SETUP_AND_DEPLOYMENT.md` |

This workspace container runs Node.js/Vite only (no JDK 25, Maven, Tomcat 9, or Oracle 26ai Free). Follow the guides in `/docs/` to build, test, and run the complete WAR stack locally.

---

## Documentation

- [Setup & Deployment Guide (Windows PowerShell, Oracle 26ai, Maven WAR, Tomcat 9)](docs/SETUP_AND_DEPLOYMENT.md)
- [REST API Reference](docs/API_REFERENCE.md)
- [Testing Guide (JUnit 5 Unit Tests + Oracle/Tomcat Integration Tests)](docs/TESTING_GUIDE.md)
