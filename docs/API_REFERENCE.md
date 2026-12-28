# Next Horizon — REST API Reference

All endpoints are served by Java 25 Servlet 4.0 classes under `/api/*` and return a consistent JSON envelope:

```json
{
  "success": true,
  "message": "Human-readable status message.",
  "data": { ... },
  "errors": null
}
```

State-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`) require the in-memory `X-CSRF-Token` header obtained from `GET /api/auth/csrf` (or login/register responses) alongside the `HttpOnly` `NH_SESSIONID` session cookie.

---

## Health & Authentication (`/api/health`, `/api/auth/*`)

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/health` | Public | Verifies Tomcat servlet & Oracle JDBC pool connectivity. |
| `GET` | `/api/auth/csrf` | Public | Returns session CSRF token (`{ csrfToken }`). |
| `GET` | `/api/auth/me` | Session | Returns authenticated user profile & role. |
| `POST` | `/api/auth/register` | Public | Registers a new account; **hardcodes `ROLE = 'USER'`**. |
| `POST` | `/api/auth/login` | Public | Authenticates with BCrypt password verification. |
| `POST` | `/api/auth/logout` | Session | Invalidates current `HttpSession`. |
| `POST` | `/api/auth/forgot-password` | Public | Sends time-limited reset link via SMTP (returns `503` if SMTP is not configured; never returns raw token). |
| `POST` | `/api/auth/reset-password` | Public | Consumes reset token hash and updates BCrypt password hash. |
| `GET` | `/api/auth/status` | Public | Returns whether initial `ADMIN` setup is still open (`NH_SYSTEM_BOOTSTRAP` + admin count). |
| `POST` | `/api/auth/bootstrap-admin` | Token | Atomically creates the single initial `ADMIN` using `admin.bootstrap.token` and `NH_SYSTEM_BOOTSTRAP` lock row. |

---

## Profile, Roles & Skills

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/profile` | User | Fetches current user's academic & social profile. |
| `PUT` | `/api/profile` | User | Updates user profile fields and target role. |
| `GET` | `/api/roles` | Public | Lists active job roles (filters: `search`, `category`, `level`). |
| `GET` | `/api/roles/{roleId}` | Public | Fetches role detail, version history, and skill mappings (`?version=`). |
| `GET` | `/api/skills` | Public | Lists master skills (`search`, `categoryId`). |
| `GET` | `/api/skills/categories` | Public | Lists skill categories. |
| `GET` | `/api/skills/claimed` | User | Lists user's self-claimed skill ratings. |
| `PUT` | `/api/skills/claimed` | User | Upserts self-claimed proficiency (`0–5`; never verified). |
| `GET` | `/api/skills/dependencies` | Public | Returns prerequisite edges & topological learning order. |

---

## Assessments & Interview Bank

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/assessments` | Public | Lists assessments and question counts (with user best score if signed in). |
| `GET` | `/api/assessments/history` | User | Lists submitted assessment attempts for the current user. |
| `GET` | `/api/assessments/interviews` | Public | Lists interview bank questions (`roleId`, `skillId`, `difficulty`, `search`). |
| `POST` | `/api/assessments/{id}/start` | User | Creates an attempt and returns questions **without `IS_CORRECT` flags**. |
| `POST` | `/api/assessments/attempts/{attemptId}/submit` | User | Grades answers transactionally and updates `NH_USER_ASSESSED_SKILLS`. |

---

## Gap Analysis, Roadmaps, Resources & Evidence

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/analysis/gap` | User | Weighted gap & priority analysis (`roleId`, `version`, `basis=ASSESSED\|VERIFIED`). |
| `GET` | `/api/analysis/priority` | User | Alias returning priority-ranked gaps for a role. |
| `GET` | `/api/analysis/readiness` | User | Weighted readiness % and coverage % summary. |
| `GET` | `/api/analysis/reality-check` | User | Compares claimed vs. assessed vs. verified evidence (`roleId`). |
| `GET` | `/api/analysis/snapshots` | User | Lists saved readiness snapshots (`roleId`). |
| `POST` | `/api/analysis/snapshots` | User | Persists a new readiness snapshot (`{ roleId, basis }`). |
| `GET` | `/api/analysis/progress` | User | Combined snapshots, submitted attempts, roadmaps, and application insights. |
| `GET` | `/api/roadmaps` | User | Lists user's roadmaps with tasks. |
| `POST` | `/api/roadmaps/generate` | User | Generates a role-based learning roadmap from current gaps. |
| `PUT` | `/api/roadmaps/tasks/{taskId}` | User | Updates task status (`NOT_STARTED`/`IN_PROGRESS`/`COMPLETED`) & progress %. |
| `GET` | `/api/resources` | Public | Lists official documentation/learning resources (`skillId`, `difficulty`, `search`). |
| `GET` | `/api/evidence` | User | Lists current user's submitted skill evidence records. |
| `POST` | `/api/evidence` | User | Submits evidence (`PENDING` until admin review). |
| `DELETE` | `/api/evidence/{id}` | User | Deletes user's own pending evidence submission. |

---

## JD Extractor & Job Applications

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/api/jd` | User | Lists user's saved JD analyses. |
| `POST` | `/api/jd/extract` | User | Rule-based keyword & alias matching (`{ rawText }`). |
| `POST` | `/api/jd/save` | User | Extracts and saves JD analysis (`{ jobTitle, companyName, rawText }`). |
| `DELETE` | `/api/jd/{id}` | User | Deletes user's own saved JD analysis. |
| `GET` | `/api/applications` | User | Paginated job applications (`search`, `status`, `page`, `pageSize`). |
| `POST` | `/api/applications` | User | Creates a new job application record. |
| `PUT` | `/api/applications/{id}` | User | Updates an owned job application. |
| `DELETE` | `/api/applications/{id}` | User | Deletes an owned job application. |
| `GET` | `/api/applications/insights` | User | Live status counts, interview rate, selection rate, and monthly activity. |

---

## Administration Console (`/api/admin/*`, requires `ROLE = 'ADMIN'`)

| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/admin/stats` | Real database counts across all core tables. |
| `GET` | `/api/admin/users` | Paginated registered user directory (`search`, `page`, `pageSize`). |
| `PUT` | `/api/admin/users/{id}/status` | Activates or deactivates another user account (`{ active }`). |
| `GET` | `/api/admin/roles` | Lists all job roles including version counts. |
| `POST` | `/api/admin/roles` | Creates a new job role with initial version 1. |
| `POST` | `/api/admin/roles/{roleId}/versions` | Creates a new immutable role version (`{ changeSummary }`). |
| `POST` | `/api/admin/mappings` | Upserts a role-skill mapping for a specific version. |
| `POST` | `/api/admin/categories` | Creates a new skill category. |
| `POST` | `/api/admin/skills` | Creates a new master skill. |
| `DELETE` | `/api/admin/skills/{id}` | Deletes a master skill. |
| `POST` | `/api/admin/dependencies` | Adds an acyclic prerequisite edge (rejects self-loops, duplicates, cycles). |
| `DELETE` | `/api/admin/dependencies/{id}` | Deletes a prerequisite dependency edge. |
| `POST` | `/api/admin/mcqs` | Adds an MCQ question and its answer options. |
| `POST` | `/api/admin/interviews` | Adds an interview preparation question. |
| `POST` | `/api/admin/resources` | Adds an official learning resource URL. |
| `DELETE` | `/api/admin/resources/{id}` | Deletes a learning resource. |
| `GET` | `/api/admin/evidence` | Lists evidence review queue (`status`). |
| `PUT` | `/api/admin/evidence/{id}/review` | Approves or rejects evidence (`{ decision, notes }`). |
| `GET` | `/api/admin/audit-logs` | Returns latest 100 administrative audit log entries. |
