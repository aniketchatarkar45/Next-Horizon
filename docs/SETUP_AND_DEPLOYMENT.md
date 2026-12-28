# Next Horizon — Setup & Deployment Guide

This guide uses **Windows PowerShell** commands for deploying the single-stack **React + Vite + Java 25 Servlet 4.0 WAR + Apache Tomcat 9 + Oracle AI Database 26ai Free** application.

---

## 1. Prerequisites

| Component | Version |
|-----------|---------|
| Java JDK | **Java 25** (`JAVA_HOME` configured) |
| Build Tool | **Apache Maven 3.9+** |
| Frontend Build | **Node.js 20+** and `npm` |
| Servlet Container | **Apache Tomcat 9** (`javax.servlet` / Servlet 4.0) |
| Database | **Oracle AI Database 26ai Free** (`FREEPDB1`) |
| JDBC Driver (managed by Maven) | `com.oracle.database.jdbc:ojdbc17` via `ojdbc-bom:23.26.4.0.0` |
| Mail Client (managed by Maven) | `com.sun.mail:jakarta.mail:1.6.7` + `com.sun.activation:jakarta.activation:1.2.2` |

Verify installations in PowerShell:

```powershell
java -version
mvn -version
node -v
sqlplus -v
```

---

## 2. Database Setup (Oracle AI Database 26ai Free)

Connect as a dedicated application schema user (for example `next_horizon` inside `FREEPDB1`), then run the scripts in strict numeric order:

```powershell
sqlplus next_horizon/YOUR_PASSWORD@//localhost:1521/FREEPDB1 "@database/oracle/01_create_tables.sql"
sqlplus next_horizon/YOUR_PASSWORD@//localhost:1521/FREEPDB1 "@database/oracle/02_constraints_and_indexes.sql"
sqlplus next_horizon/YOUR_PASSWORD@//localhost:1521/FREEPDB1 "@database/oracle/03_sequences.sql"
sqlplus next_horizon/YOUR_PASSWORD@//localhost:1521/FREEPDB1 "@database/oracle/04_master_data.sql"
sqlplus next_horizon/YOUR_PASSWORD@//localhost:1521/FREEPDB1 "@database/oracle/05_optional_sample_data.sql"
```

### Upgrading an existing Oracle schema for atomic first-admin lock
If you already executed scripts `01`–`04` before `NH_SYSTEM_BOOTSTRAP` was added, run:

```sql
CREATE TABLE NH_SYSTEM_BOOTSTRAP (
    BOOTSTRAP_ID        NUMBER(1)       NOT NULL,
    ADMIN_INITIALIZED   NUMBER(1)       DEFAULT 0 NOT NULL,
    ADMIN_USER_ID       NUMBER(19)      NULL,
    INITIALIZED_AT      TIMESTAMP       NULL
);
ALTER TABLE NH_SYSTEM_BOOTSTRAP ADD CONSTRAINT PK_NH_SYS_BOOTSTRAP PRIMARY KEY (BOOTSTRAP_ID);
ALTER TABLE NH_SYSTEM_BOOTSTRAP ADD CONSTRAINT CK_NH_SYS_BOOT_SINGLETON CHECK (BOOTSTRAP_ID = 1);
ALTER TABLE NH_SYSTEM_BOOTSTRAP ADD CONSTRAINT CK_NH_SYS_BOOT_INIT CHECK (ADMIN_INITIALIZED IN (0, 1));
ALTER TABLE NH_SYSTEM_BOOTSTRAP ADD CONSTRAINT FK_NH_SYS_BOOT_ADMIN FOREIGN KEY (ADMIN_USER_ID) REFERENCES NH_USERS (USER_ID) ON DELETE SET NULL;
INSERT INTO NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID, ADMIN_INITIALIZED, ADMIN_USER_ID, INITIALIZED_AT) VALUES (1, 0, NULL, NULL);
COMMIT;
```

### What `04_master_data.sql` loads
- 7 skill categories, 26 canonical skills, 60 JD keyword aliases, 16 acyclic dependency edges
- 5 job role tracks (`Java Full Stack`, `Frontend`, `Backend`, `Data`, `DevOps`), each with 2 immutable versions
- 5 MCQ assessments, 32 MCQ questions (128 options), 80 interview questions (16 per track)
- 20 official documentation URLs
- 1 singleton lock row in `NH_SYSTEM_BOOTSTRAP` (`BOOTSTRAP_ID = 1, ADMIN_INITIALIZED = 0`)
- **Zero** fabricated users, zero fake applications, and zero synthetic analytics

---

## 3. External Database, Security & SMTP Configuration

Never commit secrets to source control. Copy the template outside the repository:

```powershell
New-Item -ItemType Directory -Force -Path "C:\nexthorizon\config"
Copy-Item "config\db.properties.example" "C:\nexthorizon\config\db.properties"
notepad "C:\nexthorizon\config\db.properties"
```

Use these exact canonical property names (identical across `AppConfig.java`, `DatabaseConnectionPool.java`, and `config/db.properties.example`):

```properties
# Oracle AI Database 26ai Free JDBC Connection (ojdbc17 + UCP)
db.url=jdbc:oracle:thin:@//localhost:1521/FREEPDB1
db.username=next_horizon
db.password=YOUR_STRONG_ORACLE_PASSWORD
db.factory=oracle.jdbc.pool.OracleDataSource

# Oracle Universal Connection Pool (UCP) settings
db.pool.initialSize=2
db.pool.minSize=2
db.pool.maxSize=15
db.pool.connectionWaitTimeout=10

# One-time secret token required by /setup-admin (minimum 16 characters)
admin.bootstrap.token=REPLACE_WITH_LONG_RANDOM_SECRET

# Base URL used in emailed password reset links (include /next-horizon if not ROOT.war)
app.baseUrl=http://localhost:8080

# Cookie Security & CORS
security.cookie.secure=false
security.cors.allowedOrigins=http://localhost:3000,http://localhost:8080

# SMTP Password Recovery (optional — leave smtp.enabled=false to return safe HTTP 503)
smtp.enabled=false
smtp.host=
smtp.port=587
smtp.username=
smtp.password=
smtp.from=
smtp.starttls=true
smtp.ssl=false
smtp.timeoutMs=10000
```

Corresponding environment variable overrides (if preferred over file values): `NH_DB_URL`, `NH_DB_USER`, `NH_DB_PASSWORD`, `NH_DB_FACTORY`, `NH_DB_POOL_INIT`, `NH_DB_POOL_MIN`, `NH_DB_POOL_MAX`, `NH_DB_WAIT_SEC`, `NH_ADMIN_BOOTSTRAP_TOKEN`, `NH_APP_BASE_URL`, `NH_COOKIE_SECURE`, `NH_CORS_ALLOWED_ORIGINS`, `NH_SMTP_ENABLED`, `NH_SMTP_HOST`, `NH_SMTP_PORT`, `NH_SMTP_USERNAME`, `NH_SMTP_PASSWORD`, `NH_SMTP_FROM`, `NH_SMTP_STARTTLS`, `NH_SMTP_SSL`, `NH_SMTP_TIMEOUT_MS`.

Point Tomcat 9 to the file via JVM property `-Dnh.config.path` (or environment variable `NH_CONFIG_PATH`).

In `C:\apache-tomcat-9\bin\setenv.bat`:

```bat
set "CATALINA_OPTS=-Dnh.config.path=C:\nexthorizon\config\db.properties"
```

---

## 4. Build the React Frontend & Maven WAR

### Option A — Deploy as `ROOT.war` (Recommended: clean root URLs `/`)

```powershell
npm install
$env:VITE_BASE_PATH="/"
$env:VITE_API_BASE_URL="/api"
npm run build
mvn clean package
Copy-Item "target\next-horizon.war" "C:\apache-tomcat-9\webapps\ROOT.war" -Force
```

Set `app.baseUrl=http://localhost:8080` in `db.properties` and access at: `http://localhost:8080/`

### Option B — Deploy under `/next-horizon/` context path

```powershell
npm install
$env:VITE_BASE_PATH="/next-horizon/"
$env:VITE_API_BASE_URL="/next-horizon/api"
npm run build
mvn clean package
Copy-Item "target\next-horizon.war" "C:\apache-tomcat-9\webapps\next-horizon.war" -Force
```

Set `app.baseUrl=http://localhost:8080/next-horizon` in `db.properties` and access at: `http://localhost:8080/next-horizon/`

> **Note:** Setting `VITE_BASE_PATH` keeps JS/CSS assets, `favicon.svg`, landing/auth images, React Router `basename`, and default API base path consistent under both `ROOT.war` and `/next-horizon.war`. `SpaFallbackFilter` passes through `/api`, `/api/*`, and static assets untouched, and forwards SPA routes to `/index.html`.

Start Tomcat 9 and verify health:

```powershell
C:\apache-tomcat-9\bin\startup.bat
Invoke-RestMethod http://localhost:8080/api/health
```

---

## 5. Secure First-Admin Account Initialization

1. Open `http://localhost:8080/setup-admin` (or `/next-horizon/setup-admin`).
2. Enter the exact `admin.bootstrap.token` from `db.properties`.
3. Provide the administrator's full name, email, and strong password.
4. Submit. Inside one Oracle transaction, the backend locks the singleton row `NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID = 1) FOR UPDATE`, verifies `ADMIN_INITIALIZED = 0` and zero existing `ADMIN` users, creates the admin account, and flips `ADMIN_INITIALIZED = 1`.
5. Simultaneous requests are serialized by Oracle's row lock on `BOOTSTRAP_ID = 1` so only one initial admin can ever be created. Subsequent attempts return HTTP `409 Conflict`.
6. Public registration (`/register`) always hardcodes `ROLE = 'USER'`.

---

## 6. SMTP Password Recovery Setup

To enable `/forgot-password` email delivery, update `C:\nexthorizon\config\db.properties` and restart Tomcat 9:

```properties
app.baseUrl=http://localhost:8080
smtp.enabled=true
smtp.host=smtp.example.org
smtp.port=587
smtp.username=YOUR_SMTP_USER
smtp.password=YOUR_SMTP_APP_PASSWORD
smtp.from=no-reply@example.org
smtp.starttls=true
smtp.ssl=false
smtp.timeoutMs=10000
```

- When `smtp.enabled=false` (or required SMTP fields are missing), `POST /api/auth/forgot-password` returns a safe HTTP `503 Service Unavailable` explaining that email recovery is not configured.
- Reset tokens are stored strictly as SHA-256 hashes in `NH_PASSWORD_RESETS` and are **never** logged or returned in API responses.
- Users clicking the emailed link (`/forgot-password?token=...`) are automatically routed to the token reset form.

---

## 7. Local Frontend Development Against Live Tomcat 9

Keep Tomcat 9 running, then start Vite dev server:

**Against `ROOT.war` (default):**
```powershell
$env:VITE_TOMCAT_URL="http://localhost:8080"
$env:VITE_TOMCAT_CONTEXT_PATH=""
npm run dev
```

**Against `/next-horizon.war`:**
```powershell
$env:VITE_TOMCAT_URL="http://localhost:8080"
$env:VITE_TOMCAT_CONTEXT_PATH="/next-horizon"
npm run dev
```

*(You can also pass `VITE_TOMCAT_URL="http://localhost:8080/next-horizon"` directly; `vite.config.ts` parses the origin and context path automatically and rewrites `Set-Cookie` paths so session cookies and CSRF tokens work on `http://localhost:3000`.)*

---

## 8. Troubleshooting

- **`ORA-12514` / connection refused:** Confirm Oracle 26ai Free listener is running and `FREEPDB1` matches `db.url`.
- **`ClassNotFoundException: javax.servlet.*`:** Next Horizon targets **Apache Tomcat 9** (`javax.servlet`, Servlet 4.0), not Tomcat 10/11.
- **`503` on Forgot Password:** Set `smtp.enabled=true`, `smtp.host`, `smtp.port`, `smtp.from` (and `smtp.password` whenever `smtp.username` is set) in `db.properties`, then restart Tomcat 9.
- **404 on static assets or images after page refresh:** Ensure `VITE_BASE_PATH` matches the WAR context path (`/` for `ROOT.war` or `/next-horizon/` for `next-horizon.war`) before running `npm run build` and `mvn clean package`.
- **`403 CSRF token invalid`:** Confirm cookies are enabled on `localhost` and requests go through the Vite proxy or same-origin Tomcat host.
