# Next Horizon — Final Single-Stack Implementation Plan & Checklist

Next Horizon (*"Discover Your Skills, Overcome Your Gaps, and Build a Better Future."*) is built as **ONE unified Java Full Stack application**: **React.js + Vite + Bootstrap 5 + Chart.js** communicating directly with **ONE backend (Java 25 + Core/Advanced Java + Servlet 4.0 on Apache Tomcat 9, Maven WAR)** and **ONE database (Oracle AI Database 26ai Free via JDBC)**.

---

## Verified Final Technical Refinements

1. **Oracle JDBC Driver Compatibility Verified (Java 25 + Oracle AI Database 26ai Free)**
   - Artifact: `com.oracle.database.jdbc:ojdbc17` (version **`23.26.4.0.0`**; `ojdbc17-production` POM option documented).
   - Why `ojdbc17` instead of `ojdbc11`: `ojdbc17` targets JDK 17+ bytecode, supports modern JDBC 4.3/4.4 APIs and JDK 25 runtimes, and is certified for Oracle AI Database 26ai, 23ai, 21c, and 19c.
2. **React Production Build Bundled Inside Maven WAR + Tomcat 9 SPA Refresh Support**
   - Maven `pom.xml` uses `maven-resources-plugin` (with optional `frontend-build` profile) to copy Vite's compiled `dist/` assets into `src/main/webapp/` inside `next-horizon.war`.
   - A dedicated `SpaRoutingFilter` (`javax.servlet.Filter`) forwards non-`/api/*`, non-static-asset GET requests directly to `/index.html` so refreshing deep React Router paths (e.g., `/dashboard`, `/roles/1`, `/admin/evidence`) returns the SPA cleanly on Tomcat 9 instead of 404.
   - Vite dev server proxies `/api` directly to `http://localhost:8080/next-horizon`.
3. **Secure First-Admin Account Initialization**
   - Public registration (`POST /api/auth/register`) hardcodes `role = USER` on the server and **ignores or rejects** any client-supplied role field.
   - First admin creation works exclusively via a secure one-time bootstrap endpoint (`POST /api/auth/bootstrap-admin`) guarded by an external server property/environment secret (`ADMIN_BOOTSTRAP_TOKEN` in `db.properties` or env var) and locked permanently once any `ADMIN` row exists in `NH_USERS` (checked atomically inside a transaction), OR via the documented Oracle SQL/Java CLI hash step.
4. **Full-Stack Implementation Across All 18 Modules**
   - Every module has complete React pages/views, centralized Fetch API service calls, Servlet 4.0 REST endpoints, Java Service business logic, JDBC `PreparedStatement` DAOs (`try-with-resources`, commit/rollback transactions), and Oracle tables/constraints/indexes/sequences.
5. **Strict Quality & State Completeness**
   - Frontend + server-side validation, consistent JSON envelope (`{ success, message, data, errors }`), safe exception mapping (no stack traces), loading skeletons, honest empty states, and dismissible error banners across every screen.
6. **Zero Fake / Mock Fallbacks**
   - No mock APIs, no `localStorage` used as a database, no fabricated user analytics, and no placeholder buttons. Master reference data (5 role tracks, 30+ MCQs, 75+ interview questions, real external learning links) is seeded cleanly in Oracle SQL; user activity and charts start genuinely empty until real user actions occur.
7. **Unit Tests & Integration Testing Guide**
   - JUnit 5 unit tests covering core deterministic engines: Skill Gap formula, Career Readiness formula, Smart Priority ranking, Skill Dependency DFS cycle detector & topological sort, JD Rule-Based Skill Extractor, and Input Validators.
   - Complete step-by-step Oracle 26ai + Apache Tomcat 9 integration testing guide with Windows PowerShell commands.

---

## Single-Stack Architecture Diagram

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                REACT.JS + VITE + BOOTSTRAP 5 + CHART.JS                 │
│   Warm Editorial CSS · React Router · Fetch API · Bundled inside WAR    │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │ HTTP / JSON  (/api/*)
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│               APACHE TOMCAT 9  —  next-horizon.war (Java 25)            │
│  Filters: Security Headers · CSRF · Auth · Admin · SpaRoutingFilter     │
│  Servlets (javax.servlet / Servlet 4.0)  →  Gson JSON Envelope          │
│  Services (Gap · Priority · Readiness · Cycle · JD · Grading · Auth)    │
│  DAOs (JDBC · ojdbc17 23.26.4.0.0 · PreparedStatement · Transactions)   │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │ External db.properties (no secrets)
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                   ORACLE AI DATABASE 26ai FREE                          │
│  01_tables.sql · 02_constraints_indexes.sql · 03_sequences.sql          │
│  04_master_data.sql (5 tracks, 30+ MCQs, 75+ interview Qs)              │
│  05_optional_demo_data.sql                                              │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## Final 18-Module Implementation Checklist

| # | Module | Frontend | Servlet API | Service + DAO | Oracle Tables |
|---|--------|----------|-------------|---------------|---------------|
| 1 | Auth & User Management | Landing, Login, Register, Forgot/Reset, Admin Claim | `/api/auth/*` | `AuthService`, `UserDao` | `NH_USERS`, `NH_PASSWORD_RESETS` |
| 2 | User Profile & Academic Info | Profile edit + avatar | `/api/profile` | `ProfileService`, `ProfileDao` | `NH_USER_PROFILES` |
| 3 | Job Role Explorer | Explorer, Detail, Compare, Version Diff | `/api/roles/*` | `JobRoleService`, `JobRoleDao` | `NH_JOB_ROLES`, `NH_JOB_ROLE_VERSIONS`, `NH_ROLE_SKILL_MAPPINGS` |
| 4 | Skills Management | Skill Directory, Categories, Filters, Claim | `/api/skills/*` | `SkillService`, `SkillDao` | `NH_SKILL_CATEGORIES`, `NH_SKILLS`, `NH_SKILL_ALIASES` |
| 5 | Skill Assessment Engine | Timed MCQ Runner, Results, History, 75+ Interview Bank | `/api/assessments/*`, `/api/interviews` | `AssessmentService`, `AssessmentDao` | `NH_ASSESSMENTS`, `NH_MCQ_QUESTIONS`, `NH_MCQ_OPTIONS`, `NH_ASSESSMENT_ATTEMPTS`, `NH_ASSESSMENT_ANSWERS`, `NH_INTERVIEW_QUESTIONS` |
| 6 | Skill Gap Analysis | Gap Matrix, Formula Breakdown, Chart.js | `/api/analysis/gaps` | `GapAnalysisService`, `SkillStateDao` | `NH_ROLE_SKILL_MAPPINGS`, `NH_USER_ASSESSED_SKILLS` |
| 7 | Smart Skill Priority | Ranked Queue + Rationale | `/api/analysis/priorities` | `PriorityEngineService` | Derived live from gaps, weights & dependencies |
| 8 | Personalized Learning Roadmap | Generate, Edit, Reorder, Progress | `/api/roadmaps/*` | `RoadmapService`, `RoadmapDao` | `NH_ROADMAPS`, `NH_ROADMAP_TASKS` |
| 9 | Learning Resources | Search, Category/Skill/Difficulty Filters | `/api/resources/*` | `ResourceService`, `ResourceDao` | `NH_LEARNING_RESOURCES` |
| 10 | Skill Evidence / Proof | Submit, Edit, Delete, Status Tracker | `/api/evidence/*` | `EvidenceService`, `EvidenceDao` | `NH_SKILL_EVIDENCE` |
| 11 | Skill Reality Check | 3-State Matrix (Claimed vs Assessed vs Verified) | `/api/analysis/reality-check` | `RealityCheckService` | `NH_USER_CLAIMED_SKILLS`, `NH_USER_ASSESSED_SKILLS`, `NH_SKILL_EVIDENCE` |
| 12 | JD Skill Extractor | Paste JD, Alias Matching, Unrecognized, Save | `/api/jd-extractor/*` | `JdExtractorService`, `JdAnalysisDao` | `NH_SKILL_ALIASES`, `NH_JD_ANALYSES` |
| 13 | Career Readiness Simulator | Weighted %, Compare Roles, Save Snapshot | `/api/readiness/*` | `ReadinessService`, `ReadinessDao` | `NH_READINESS_SNAPSHOTS` |
| 14 | Skill Dependency Map | Prerequisite Chains, Ordered Path, Cycle Guard | `/api/dependencies/*` | `DependencyService`, `DependencyDao` | `NH_SKILL_DEPENDENCIES` |
| 15 | Job Applications Tracker | CRUD, Search, Status Filter, Pagination | `/api/applications/*` | `ApplicationService`, `ApplicationDao` | `NH_JOB_APPLICATIONS` |
| 16 | Application Pattern Insights | Status, Monthly, Conversion Chart.js | `/api/analytics/applications` | `AnalyticsService` | Aggregated live from `NH_JOB_APPLICATIONS` |
| 17 | Progress Analytics & History | Readiness Trend, Scores, Roadmap Chart.js | `/api/analytics/progress` | `AnalyticsService` | Aggregated live from snapshots, attempts, roadmaps |
| 18 | Admin Panel & Management | Stats, Users, Roles, Skills, Deps, MCQs, Interviews, Resources, Evidence Review | `/api/admin/*` | `AdminService`, `AuditDao` | All master tables + `NH_AUDIT_LOGS` |

---

## Verification Status Legend

- **Frontend (React + Vite + Bootstrap 5 + Chart.js)**: Compiled, type-checked, and linted directly inside this workspace.
- **Java 25 Backend + JUnit 5 Tests + Maven WAR + Oracle 26ai SQL**: Written complete and audited for Servlet 4.0 / JDBC / `ojdbc17:23.26.4.0.0` / Oracle SQL syntax; ready for local `mvn test`, `mvn clean package`, Tomcat 9 deployment, and Oracle AI Database 26ai Free execution (this container has no JDK 25, Maven, Tomcat 9, or Oracle server).
