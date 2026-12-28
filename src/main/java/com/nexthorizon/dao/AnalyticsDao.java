package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;

import java.sql.*;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

public class AnalyticsDao {
    public void writeAuditLog(Long actorUserId, String actionType, String entityType, Long entityId, String summary) {
        String sql = "INSERT INTO NH_AUDIT_LOGS (AUDIT_ID, ACTOR_USER_ID, ACTION_TYPE, ENTITY_TYPE, ENTITY_ID, SUMMARY) VALUES (SEQ_NH_AUDIT_LOGS.NEXTVAL, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (actorUserId == null) ps.setNull(1, Types.BIGINT); else ps.setLong(1, actorUserId);
            ps.setString(2, actionType);
            ps.setString(3, entityType);
            if (entityId == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, entityId);
            ps.setString(5, summary.length() > 490 ? summary.substring(0, 490) : summary);
            ps.executeUpdate();
        } catch (SQLException ex) {
            System.err.println("[NextHorizon] Audit log write failed: " + ex.getMessage());
        }
    }

    public List<Map<String, Object>> listAuditLogs(int limit) throws SQLException {
        String sql = """
            SELECT a.AUDIT_ID, u.EMAIL AS ACTOR_EMAIL, a.ACTION_TYPE, a.ENTITY_TYPE, a.ENTITY_ID, a.SUMMARY, a.CREATED_AT
              FROM NH_AUDIT_LOGS a
              LEFT JOIN NH_USERS u ON u.USER_ID = a.ACTOR_USER_ID
             ORDER BY a.CREATED_AT DESC
             FETCH FIRST ? ROWS ONLY
            """;
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, Math.min(limit, 200)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("auditId", rs.getLong("AUDIT_ID"));
                    m.put("actorEmail", rs.getString("ACTOR_EMAIL"));
                    m.put("actionType", rs.getString("ACTION_TYPE"));
                    m.put("entityType", rs.getString("ENTITY_TYPE"));
                    long eid = rs.getLong("ENTITY_ID");
                    m.put("entityId", rs.wasNull() ? null : eid);
                    m.put("summary", rs.getString("SUMMARY"));
                    Timestamp ts = rs.getTimestamp("CREATED_AT");
                    m.put("createdAt", ts == null ? null : ts.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    // Module 12: JD Analyses
    public long saveJdAnalysis(long userId, String jobTitle, String company, String rawText, String matchedJson, String unrecognizedJson, int matchCount) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_JD_ANALYSES");
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO NH_JD_ANALYSES (ANALYSIS_ID, USER_ID, JOB_TITLE, COMPANY_NAME, RAW_TEXT, MATCHED_SKILLS_JSON, UNRECOGNIZED_JSON, MATCH_COUNT) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, id);
                ps.setLong(2, userId);
                ps.setString(3, jobTitle);
                ps.setString(4, company);
                ps.setString(5, rawText);
                ps.setString(6, matchedJson);
                ps.setString(7, unrecognizedJson);
                ps.setInt(8, matchCount);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public List<Map<String, Object>> listJdAnalyses(long userId) throws SQLException {
        String sql = "SELECT ANALYSIS_ID, JOB_TITLE, COMPANY_NAME, MATCH_COUNT, MATCHED_SKILLS_JSON, UNRECOGNIZED_JSON, CREATED_AT FROM NH_JD_ANALYSES WHERE USER_ID = ? ORDER BY CREATED_AT DESC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("analysisId", rs.getLong("ANALYSIS_ID"));
                    m.put("jobTitle", rs.getString("JOB_TITLE"));
                    m.put("companyName", rs.getString("COMPANY_NAME"));
                    m.put("matchCount", rs.getInt("MATCH_COUNT"));
                    m.put("matchedSkillsJson", rs.getString("MATCHED_SKILLS_JSON"));
                    m.put("unrecognizedJson", rs.getString("UNRECOGNIZED_JSON"));
                    Timestamp ts = rs.getTimestamp("CREATED_AT");
                    m.put("createdAt", ts == null ? null : ts.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    public boolean deleteJdAnalysisOwned(long userId, long analysisId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM NH_JD_ANALYSES WHERE ANALYSIS_ID = ? AND USER_ID = ?")) {
            ps.setLong(1, analysisId);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // Module 13 & 17: Readiness Snapshots
    public long saveSnapshot(long userId, long roleId, int roleVersion, double readiness, double coverage, int strong, int weak, int missing, double totalWeight, String basis, String breakdownJson) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_READINESS_SNAPSHOTS");
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO NH_READINESS_SNAPSHOTS (SNAPSHOT_ID, USER_ID, ROLE_ID, ROLE_VERSION, READINESS_PERCENT, COVERAGE_PERCENT, STRONG_COUNT, WEAK_COUNT, MISSING_COUNT, TOTAL_WEIGHT, BASIS, BREAKDOWN_JSON) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, id);
                ps.setLong(2, userId);
                ps.setLong(3, roleId);
                ps.setInt(4, roleVersion);
                ps.setDouble(5, readiness);
                ps.setDouble(6, coverage);
                ps.setInt(7, strong);
                ps.setInt(8, weak);
                ps.setInt(9, missing);
                ps.setDouble(10, totalWeight);
                ps.setString(11, basis);
                ps.setString(12, breakdownJson);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public List<Map<String, Object>> listSnapshots(long userId, Long roleId) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT s.SNAPSHOT_ID, s.ROLE_ID, r.NAME AS ROLE_NAME, s.ROLE_VERSION,
                   s.READINESS_PERCENT, s.COVERAGE_PERCENT, s.STRONG_COUNT, s.WEAK_COUNT,
                   s.MISSING_COUNT, s.TOTAL_WEIGHT, s.BASIS, s.CAPTURED_AT
              FROM NH_READINESS_SNAPSHOTS s
              JOIN NH_JOB_ROLES r ON r.ROLE_ID = s.ROLE_ID
             WHERE s.USER_ID = ?
            """);
        if (roleId != null) sql.append(" AND s.ROLE_ID = ?");
        sql.append(" ORDER BY s.CAPTURED_AT ASC");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setLong(1, userId);
            if (roleId != null) ps.setLong(2, roleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("snapshotId", rs.getLong("SNAPSHOT_ID"));
                    m.put("roleId", rs.getLong("ROLE_ID"));
                    m.put("roleName", rs.getString("ROLE_NAME"));
                    m.put("roleVersion", rs.getInt("ROLE_VERSION"));
                    m.put("readinessPercent", rs.getDouble("READINESS_PERCENT"));
                    m.put("coveragePercent", rs.getDouble("COVERAGE_PERCENT"));
                    m.put("strongCount", rs.getInt("STRONG_COUNT"));
                    m.put("weakCount", rs.getInt("WEAK_COUNT"));
                    m.put("missingCount", rs.getInt("MISSING_COUNT"));
                    m.put("totalWeight", rs.getDouble("TOTAL_WEIGHT"));
                    m.put("basis", rs.getString("BASIS"));
                    Timestamp ts = rs.getTimestamp("CAPTURED_AT");
                    m.put("capturedAt", ts == null ? null : ts.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    // Module 15: Job Applications Tracker
    public Map<String, Object> listApplications(long userId, String search, String status, int page, int pageSize) throws SQLException {
        StringBuilder where = new StringBuilder(" WHERE USER_ID = ?");
        List<Object> params = new ArrayList<>();
        params.add(userId);
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(COMPANY_NAME) LIKE ? OR LOWER(JOB_TITLE) LIKE ?)");
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(like); params.add(like);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND UPPER(STATUS) = UPPER(?)");
            params.add(status.trim());
        }
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            int total;
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM NH_JOB_APPLICATIONS" + where)) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getInt(1) : 0;
                }
            }
            List<Map<String, Object>> items = new ArrayList<>();
            String listSql = """
                SELECT APPLICATION_ID, COMPANY_NAME, JOB_TITLE, JOB_URL, LOCATION,
                       APPLICATION_DATE, INTERVIEW_DATE, STATUS, SALARY_RANGE, NOTES, CREATED_AT
                  FROM NH_JOB_APPLICATIONS
                """ + where + " ORDER BY APPLICATION_DATE DESC, APPLICATION_ID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            try (PreparedStatement ps = conn.prepareStatement(listSql)) {
                int i = 0;
                for (; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                ps.setInt(i + 1, (page - 1) * pageSize);
                ps.setInt(i + 2, pageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("applicationId", rs.getLong("APPLICATION_ID"));
                        m.put("companyName", rs.getString("COMPANY_NAME"));
                        m.put("jobTitle", rs.getString("JOB_TITLE"));
                        m.put("jobUrl", rs.getString("JOB_URL"));
                        m.put("location", rs.getString("LOCATION"));
                        Date ad = rs.getDate("APPLICATION_DATE");
                        Date id = rs.getDate("INTERVIEW_DATE");
                        m.put("applicationDate", ad == null ? null : ad.toLocalDate().toString());
                        m.put("interviewDate", id == null ? null : id.toLocalDate().toString());
                        m.put("status", rs.getString("STATUS"));
                        m.put("salaryRange", rs.getString("SALARY_RANGE"));
                        m.put("notes", rs.getString("NOTES"));
                        items.add(m);
                    }
                }
            }
            return Map.of("items", items, "total", total, "page", page, "pageSize", pageSize);
        }
    }

    public long createApplication(long userId, String company, String title, String url, String location, LocalDate appDate, LocalDate interviewDate, String status, String salary, String notes) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_JOB_APPLICATIONS");
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO NH_JOB_APPLICATIONS (APPLICATION_ID, USER_ID, COMPANY_NAME, JOB_TITLE, JOB_URL, LOCATION, APPLICATION_DATE, INTERVIEW_DATE, STATUS, SALARY_RANGE, NOTES) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, id);
                ps.setLong(2, userId);
                ps.setString(3, company);
                ps.setString(4, title);
                ps.setString(5, url);
                ps.setString(6, location);
                ps.setDate(7, Date.valueOf(appDate));
                if (interviewDate == null) ps.setNull(8, Types.DATE); else ps.setDate(8, Date.valueOf(interviewDate));
                ps.setString(9, status);
                ps.setString(10, salary);
                ps.setString(11, notes);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public boolean updateApplicationOwned(long userId, long appId, String company, String title, String url, String location, LocalDate appDate, LocalDate interviewDate, String status, String salary, String notes) throws SQLException {
        String sql = """
            UPDATE NH_JOB_APPLICATIONS
               SET COMPANY_NAME = ?, JOB_TITLE = ?, JOB_URL = ?, LOCATION = ?,
                   APPLICATION_DATE = ?, INTERVIEW_DATE = ?, STATUS = ?, SALARY_RANGE = ?, NOTES = ?, UPDATED_AT = SYSTIMESTAMP
             WHERE APPLICATION_ID = ? AND USER_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, company);
            ps.setString(2, title);
            ps.setString(3, url);
            ps.setString(4, location);
            ps.setDate(5, Date.valueOf(appDate));
            if (interviewDate == null) ps.setNull(6, Types.DATE); else ps.setDate(6, Date.valueOf(interviewDate));
            ps.setString(7, status);
            ps.setString(8, salary);
            ps.setString(9, notes);
            ps.setLong(10, appId);
            ps.setLong(11, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteApplicationOwned(long userId, long appId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM NH_JOB_APPLICATIONS WHERE APPLICATION_ID = ? AND USER_ID = ?")) {
            ps.setLong(1, appId);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // Module 16: Real database Application Pattern Insights
    public Map<String, Object> getApplicationInsights(long userId) throws SQLException {
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        List<Map<String, Object>> monthly = new ArrayList<>();
        int total = 0, shortlisted = 0, interviews = 0, selected = 0;

        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT STATUS, COUNT(*) AS CNT FROM NH_JOB_APPLICATIONS WHERE USER_ID = ? GROUP BY STATUS")) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String st = rs.getString("STATUS");
                        int c = rs.getInt("CNT");
                        byStatus.put(st, c);
                        total += c;
                        if ("SHORTLISTED".equals(st)) shortlisted += c;
                        if ("INTERVIEW".equals(st)) interviews += c;
                        if ("SELECTED".equals(st)) selected += c;
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TO_CHAR(APPLICATION_DATE, 'YYYY-MM') AS YM, COUNT(*) AS CNT, SUM(CASE WHEN INTERVIEW_DATE IS NOT NULL THEN 1 ELSE 0 END) AS INT_CNT FROM NH_JOB_APPLICATIONS WHERE USER_ID = ? GROUP BY TO_CHAR(APPLICATION_DATE, 'YYYY-MM') ORDER BY YM")) {
                ps.setLong(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        monthly.add(Map.of(
                            "month", rs.getString("YM"),
                            "applications", rs.getInt("CNT"),
                            "interviews", rs.getInt("INT_CNT")
                        ));
                    }
                }
            }
        }
        double interviewRate = total == 0 ? 0.0 : Math.round(((double) (interviews + selected) / total) * 10000.0) / 100.0;
        double selectionRate = total == 0 ? 0.0 : Math.round(((double) selected / total) * 10000.0) / 100.0;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("shortlisted", shortlisted);
        result.put("interviews", interviews);
        result.put("selected", selected);
        result.put("interviewRatePercent", interviewRate);
        result.put("selectionRatePercent", selectionRate);
        result.put("byStatus", byStatus);
        result.put("monthlyActivity", monthly);
        return result;
    }

    // Module 18: Real live Admin Statistics
    public Map<String, Object> getAdminStats() throws SQLException {
        Map<String, Object> stats = new LinkedHashMap<>();
        String[] queries = {
            "totalUsers:SELECT COUNT(*) FROM NH_USERS",
            "totalRoles:SELECT COUNT(*) FROM NH_JOB_ROLES",
            "totalSkills:SELECT COUNT(*) FROM NH_SKILLS",
            "totalDependencies:SELECT COUNT(*) FROM NH_SKILL_DEPENDENCIES",
            "totalMcqQuestions:SELECT COUNT(*) FROM NH_MCQ_QUESTIONS",
            "totalInterviewQuestions:SELECT COUNT(*) FROM NH_INTERVIEW_QUESTIONS",
            "totalResources:SELECT COUNT(*) FROM NH_LEARNING_RESOURCES",
            "pendingEvidence:SELECT COUNT(*) FROM NH_SKILL_EVIDENCE WHERE STATUS = 'PENDING'",
            "totalAttempts:SELECT COUNT(*) FROM NH_ASSESSMENT_ATTEMPTS WHERE STATUS = 'SUBMITTED'",
            "totalApplications:SELECT COUNT(*) FROM NH_JOB_APPLICATIONS"
        };
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            for (String q : queries) {
                String[] parts = q.split(":", 2);
                try (PreparedStatement ps = conn.prepareStatement(parts[1]);
                     ResultSet rs = ps.executeQuery()) {
                    stats.put(parts[0], rs.next() ? rs.getInt(1) : 0);
                }
            }
        }
        return stats;
    }

    private long nextSeq(Connection conn, String seq) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT " + seq + ".NEXTVAL FROM DUAL");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
