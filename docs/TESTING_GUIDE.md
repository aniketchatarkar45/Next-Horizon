# Next Horizon — Testing & Verification Guide

---

## 1. JUnit 5 Unit Tests (Business Logic)

The test suite under `src/test/java/com/nexthorizon/` covers all pure Java business rules and security helpers without requiring a live Oracle instance:

| Test Class | Coverage |
|------------|----------|
| `SkillMathUtilTest` | Gap formula `G = max(0, R - U)`, exclusion of `R = 0`, `No Active Requirements` when total weight = 0, `null` (unassessed) vs `0` (confirmed zero), readiness % & coverage % rounding |
| `GraphCycleUtilTest` | Self-dependency rejection, duplicate edge detection, direct/indirect cycle detection, deterministic topological learning order |
| `JdExtractorUtilTest` | Rule-based canonical skill matching, alias resolution, case-insensitive boundary matching, unrecognized technical token extraction |
| `ValidationUtilTest` | Email format, password strength rules, `http/https` URL validation, ISO dates, pagination clamping |
| `PasswordUtilTest` | BCrypt salted hash uniqueness and positive/negative password verification |
| `AppConfigTest` | Canonical `nh.config.path` / `NH_CONFIG_PATH`, `db.pool.minSize` / `db.pool.maxSize`, `app.baseUrl` normalization, and SMTP completeness checks |
| `AuthServiceTest` | Concurrent first-admin bootstrap race (only 1 wins), unconfigured SMTP returns HTTP `503`, configured SMTP sends link without exposing raw token, SMTP failure cleans up stored hash |

Run on your local machine with JDK 25 and Maven installed:

```powershell
mvn test
```

> **Honest Status:** These JUnit 5 tests could **not** be executed inside the AI Studio Linux preview container because JDK 25 and Maven are not installed here. Run `mvn test` locally before deploying to Tomcat 9.

---

## 2. Oracle 26ai & Tomcat 9 End-to-End Integration Checklist

Execute these checks after deploying `ROOT.war` (or `next-horizon.war`) to Apache Tomcat 9 connected to Oracle AI Database 26ai Free:

1. **Database Health:** `GET /api/health` returns `200 OK` with live Oracle connection status.
2. **Public Signup Restriction:**
   - Register via `/register` sending an extra `"role": "ADMIN"` field in the JSON body using DevTools or `Invoke-RestMethod`.
   - Confirm Oracle `NH_USERS.ROLE` is stored strictly as `'USER'`.
3. **First-Admin Bootstrap Atomic Lock:**
   - Attempt `/setup-admin` with a wrong token → expect `403 Forbidden`.
   - Fire two simultaneous `POST /api/auth/bootstrap-admin` requests with the valid `admin.bootstrap.token` and distinct emails → confirm exactly **one** returns `201 Created`, the other returns `409 Conflict`, and `NH_SYSTEM_BOOTSTRAP.ADMIN_INITIALIZED = 1`.
   - Retry `/setup-admin` → expect `409 Conflict` (locked permanently).
4. **SMTP Password Recovery:**
   - With `smtp.enabled=false`, call `POST /api/auth/forgot-password` → expect safe `503 Service Unavailable`.
   - With valid SMTP properties, request recovery for an active account → confirm email arrives with `/forgot-password?token=...`, response JSON contains no token, Tomcat logs contain no raw token, and `NH_PASSWORD_RESETS.TOKEN_HASH` stores only the SHA-256 hash.
5. **SPA Route Refresh:**
   - Navigate directly to `/roles/1001`, `/gap-analysis`, and `/admin`.
   - Press `F5` / Refresh in the browser → page reloads cleanly with no Tomcat 404.
6. **Assessment Answer-Key Protection:**
   - Start an assessment (`POST /api/assessments/{id}/start`).
   - Inspect JSON response in browser DevTools Network tab → confirm **no** `isCorrect` / `IS_CORRECT` field exists anywhere in the payload.
   - Submit answers twice for the same `attemptId` → second submit returns `409 Conflict` / duplicate guard error.
7. **Self-Claim vs. Verification Integrity:**
   - Set a self-claim of `5/5` on `/skills`.
   - Open `/readiness` → confirm readiness does **not** increase from self-claimed skills alone.
   - Submit evidence on `/evidence` → confirm status is `PENDING` and does not count as verified until approved by `ADMIN` in `/admin`.
8. **Dependency Cycle Guard:**
   - In `/admin` → Dependencies, try adding an edge `A → B` when `B → A` already exists, a self-loop `A → A`, and a duplicate edge.
   - Confirm each returns `409 Conflict` with a descriptive error message.
9. **Empty States & Zero Fabricated Analytics:**
   - Sign in as a brand-new user and open `/application-insights` and `/progress`.
   - Confirm honest empty states are shown (`total === 0`, zero snapshots, zero attempts) with no fake charts.
10. **Ownership Isolation (IDOR Check):**
    - Create an application as User A and attempt `DELETE /api/applications/{id}` while signed in as User B.
    - Confirm `403 Forbidden` is returned and User A's record remains intact in Oracle.
11. **CSRF Enforcement:**
    - Send a `POST /api/applications` request with a valid session cookie but missing `X-CSRF-Token` header → confirm `403 Forbidden`.
