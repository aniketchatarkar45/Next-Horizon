package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;

import java.sql.*;
import java.util.*;

public class EvidenceDao {
    public Map<Long, Integer> getClaimedSkills(long userId) throws SQLException {
        String sql = "SELECT SKILL_ID, PROFICIENCY_LEVEL FROM NH_USER_CLAIMED_SKILLS WHERE USER_ID = ?";
        Map<Long, Integer> map = new HashMap<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) map.put(rs.getLong(1), rs.getInt(2));
            }
        }
        return map;
    }

    public Map<Long, Integer> getAssessedSkills(long userId) throws SQLException {
        String sql = "SELECT SKILL_ID, PROFICIENCY_LEVEL FROM NH_USER_ASSESSED_SKILLS WHERE USER_ID = ?";
        Map<Long, Integer> map = new HashMap<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) map.put(rs.getLong(1), rs.getInt(2));
            }
        }
        return map;
    }

    /** Only APPROVED evidence counts as verified (Business Rule 7). */
    public Set<Long> getVerifiedSkillIds(long userId) throws SQLException {
        String sql = "SELECT DISTINCT SKILL_ID FROM NH_SKILL_EVIDENCE WHERE USER_ID = ? AND STATUS = 'APPROVED'";
        Set<Long> set = new HashSet<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) set.add(rs.getLong(1));
            }
        }
        return set;
    }

    public void upsertClaimedSkill(long userId, long skillId, int level, String notes) throws SQLException {
        String sql = """
            MERGE INTO NH_USER_CLAIMED_SKILLS dst
            USING (SELECT ? AS USER_ID, ? AS SKILL_ID FROM DUAL) src
               ON (dst.USER_ID = src.USER_ID AND dst.SKILL_ID = src.SKILL_ID)
            WHEN MATCHED THEN
              UPDATE SET dst.PROFICIENCY_LEVEL = ?, dst.NOTES = ?, dst.UPDATED_AT = SYSTIMESTAMP
            WHEN NOT MATCHED THEN
              INSERT (CLAIMED_ID, USER_ID, SKILL_ID, PROFICIENCY_LEVEL, NOTES)
              VALUES (SEQ_NH_USER_CLAIMED_SKILLS.NEXTVAL, ?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, skillId);
            ps.setInt(3, level);
            ps.setString(4, notes);
            ps.setLong(5, userId);
            ps.setLong(6, skillId);
            ps.setInt(7, level);
            ps.setString(8, notes);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> listEvidenceForUser(long userId) throws SQLException {
        String sql = """
            SELECT e.EVIDENCE_ID, e.SKILL_ID, s.NAME AS SKILL_NAME, e.EVIDENCE_TYPE,
                   e.TITLE, e.EVIDENCE_URL, e.DESCRIPTION, e.STATUS,
                   e.REVIEW_NOTES, e.REVIEWED_AT, e.CREATED_AT
              FROM NH_SKILL_EVIDENCE e
              JOIN NH_SKILLS s ON s.SKILL_ID = e.SKILL_ID
             WHERE e.USER_ID = ?
             ORDER BY e.CREATED_AT DESC
            """;
        return queryEvidence(sql, userId, null);
    }

    public List<Map<String, Object>> listAllEvidenceAdmin(String statusFilter) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT e.EVIDENCE_ID, e.USER_ID, u.EMAIL AS USER_EMAIL, p.FULL_NAME AS USER_NAME,
                   e.SKILL_ID, s.NAME AS SKILL_NAME, e.EVIDENCE_TYPE,
                   e.TITLE, e.EVIDENCE_URL, e.DESCRIPTION, e.STATUS,
                   e.REVIEW_NOTES, e.REVIEWED_AT, e.CREATED_AT
              FROM NH_SKILL_EVIDENCE e
              JOIN NH_SKILLS s ON s.SKILL_ID = e.SKILL_ID
              JOIN NH_USERS u ON u.USER_ID = e.USER_ID
              LEFT JOIN NH_USER_PROFILES p ON p.USER_ID = e.USER_ID
            """);
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append(" WHERE e.STATUS = ?");
        }
        sql.append(" ORDER BY CASE WHEN e.STATUS = 'PENDING' THEN 0 ELSE 1 END, e.CREATED_AT DESC");
        return queryEvidence(sql.toString(), null, statusFilter);
    }

    private List<Map<String, Object>> queryEvidence(String sql, Long userId, String status) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (userId != null) ps.setLong(1, userId);
            else if (status != null && !status.isBlank()) ps.setString(1, status.trim().toUpperCase(Locale.ROOT));
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                boolean hasUserInfo = hasColumn(md, "USER_EMAIL");
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("evidenceId", rs.getLong("EVIDENCE_ID"));
                    if (hasUserInfo) {
                        m.put("userId", rs.getLong("USER_ID"));
                        m.put("userEmail", rs.getString("USER_EMAIL"));
                        m.put("userName", rs.getString("USER_NAME"));
                    }
                    m.put("skillId", rs.getLong("SKILL_ID"));
                    m.put("skillName", rs.getString("SKILL_NAME"));
                    m.put("evidenceType", rs.getString("EVIDENCE_TYPE"));
                    m.put("title", rs.getString("TITLE"));
                    m.put("evidenceUrl", rs.getString("EVIDENCE_URL"));
                    m.put("description", rs.getString("DESCRIPTION"));
                    m.put("status", rs.getString("STATUS"));
                    m.put("reviewNotes", rs.getString("REVIEW_NOTES"));
                    Timestamp rev = rs.getTimestamp("REVIEWED_AT");
                    Timestamp cr = rs.getTimestamp("CREATED_AT");
                    m.put("reviewedAt", rev == null ? null : rev.toInstant().toString());
                    m.put("createdAt", cr == null ? null : cr.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    public long createEvidence(long userId, long skillId, String type, String title, String url, String description) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id;
            try (PreparedStatement ps = conn.prepareStatement("SELECT SEQ_NH_SKILL_EVIDENCE.NEXTVAL FROM DUAL");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                id = rs.getLong(1);
            }
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO NH_SKILL_EVIDENCE (EVIDENCE_ID, USER_ID, SKILL_ID, EVIDENCE_TYPE, TITLE, EVIDENCE_URL, DESCRIPTION, STATUS) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING')")) {
                ps.setLong(1, id);
                ps.setLong(2, userId);
                ps.setLong(3, skillId);
                ps.setString(4, type);
                ps.setString(5, title);
                ps.setString(6, url);
                ps.setString(7, description);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public boolean updateEvidenceOwned(long userId, long evidenceId, String title, String type, String url, String description) throws SQLException {
        // Editing resets status to PENDING for re-review; strictly owned by userId
        String sql = """
            UPDATE NH_SKILL_EVIDENCE
               SET TITLE = ?, EVIDENCE_TYPE = ?, EVIDENCE_URL = ?, DESCRIPTION = ?,
                   STATUS = 'PENDING', REVIEWER_USER_ID = NULL, REVIEWED_AT = NULL, UPDATED_AT = SYSTIMESTAMP
             WHERE EVIDENCE_ID = ? AND USER_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, type);
            ps.setString(3, url);
            ps.setString(4, description);
            ps.setLong(5, evidenceId);
            ps.setLong(6, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteEvidenceOwned(long userId, long evidenceId) throws SQLException {
        String sql = "DELETE FROM NH_SKILL_EVIDENCE WHERE EVIDENCE_ID = ? AND USER_ID = ? AND STATUS <> 'APPROVED'";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, evidenceId);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean reviewEvidence(long reviewerId, long evidenceId, String decision, String notes) throws SQLException {
        String sql = """
            UPDATE NH_SKILL_EVIDENCE
               SET STATUS = ?, REVIEWER_USER_ID = ?, REVIEW_NOTES = ?, REVIEWED_AT = SYSTIMESTAMP, UPDATED_AT = SYSTIMESTAMP
             WHERE EVIDENCE_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, decision);
            ps.setLong(2, reviewerId);
            ps.setString(3, notes);
            ps.setLong(4, evidenceId);
            return ps.executeUpdate() > 0;
        }
    }

    private boolean hasColumn(ResultSetMetaData md, String col) throws SQLException {
        for (int i = 1; i <= md.getColumnCount(); i++) {
            if (col.equalsIgnoreCase(md.getColumnLabel(i))) return true;
        }
        return false;
    }
}
