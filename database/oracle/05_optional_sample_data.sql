-- ============================================================================
-- Next Horizon — Oracle AI Database 26ai Free Schema
-- Script 05: Optional Local Verification Guide (NO fabricated analytics)
--
-- IMPORTANT:
-- Do NOT insert plaintext passwords or fabricated user activity/analytics.
-- To test user & admin flows cleanly:
--   1. Configure admin.bootstrap.token in your external db.properties file.
--   2. Start Tomcat 9 with -Dnh.config.path=/path/to/db.properties (or NH_CONFIG_PATH env var).
--   3. Open /setup-admin in the browser (or POST /api/auth/bootstrap-admin)
--      to create the FIRST ADMIN account with a BCrypt-hashed password.
--      That endpoint permanently locks itself once any ADMIN row exists.
--   4. Register regular student/job-seeker accounts through /register.
--      Public registration ALWAYS assigns ROLE = 'USER' regardless of input.
--   5. Take an actual assessment, claim skills, submit evidence, and log real
--      applications to populate analytics charts organically from Oracle rows.
-- ============================================================================

-- Verification queries you can run anytime in SQL*Plus / SQLcl:
SELECT TABLE_NAME, NUM_ROWS
  FROM USER_TABLES
 WHERE TABLE_NAME LIKE 'NH_%'
 ORDER BY TABLE_NAME;

SELECT COUNT(*) AS JOB_ROLES FROM NH_JOB_ROLES;
SELECT COUNT(*) AS ROLE_VERSIONS FROM NH_JOB_ROLE_VERSIONS;
SELECT COUNT(*) AS SKILLS FROM NH_SKILLS;
SELECT COUNT(*) AS DEPENDENCIES FROM NH_SKILL_DEPENDENCIES;
SELECT COUNT(*) AS MCQ_QUESTIONS FROM NH_MCQ_QUESTIONS;
SELECT COUNT(*) AS INTERVIEW_QUESTIONS FROM NH_INTERVIEW_QUESTIONS;
SELECT COUNT(*) AS LEARNING_RESOURCES FROM NH_LEARNING_RESOURCES;
SELECT BOOTSTRAP_ID, ADMIN_INITIALIZED, ADMIN_USER_ID, INITIALIZED_AT FROM NH_SYSTEM_BOOTSTRAP;
