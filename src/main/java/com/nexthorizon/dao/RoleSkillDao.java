package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;
import com.nexthorizon.util.GraphCycleUtil;
import com.nexthorizon.util.JdExtractorUtil;

import java.sql.*;
import java.util.*;

public class RoleSkillDao {
    public List<Map<String, Object>> listCategories() throws SQLException {
        String sql = "SELECT CATEGORY_ID, NAME, DESCRIPTION, DISPLAY_ORDER FROM NH_SKILL_CATEGORIES ORDER BY DISPLAY_ORDER, NAME";
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("categoryId", rs.getLong("CATEGORY_ID"));
                m.put("name", rs.getString("NAME"));
                m.put("description", rs.getString("DESCRIPTION"));
                m.put("displayOrder", rs.getInt("DISPLAY_ORDER"));
                list.add(m);
            }
        }
        return list;
    }

    public List<Map<String, Object>> listSkills(String search, Long categoryId) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT s.SKILL_ID, s.CATEGORY_ID, c.NAME AS CATEGORY_NAME,
                   s.NAME, s.DESCRIPTION, s.MAX_PROFICIENCY
              FROM NH_SKILLS s
              JOIN NH_SKILL_CATEGORIES c ON c.CATEGORY_ID = s.CATEGORY_ID
             WHERE 1=1
            """);
        List<Object> params = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(s.NAME) LIKE ? OR LOWER(NVL(s.DESCRIPTION,'')) LIKE ?)");
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(like);
            params.add(like);
        }
        if (categoryId != null) {
            sql.append(" AND s.CATEGORY_ID = ?");
            params.add(categoryId);
        }
        sql.append(" ORDER BY c.DISPLAY_ORDER, s.NAME");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("skillId", rs.getLong("SKILL_ID"));
                    m.put("categoryId", rs.getLong("CATEGORY_ID"));
                    m.put("categoryName", rs.getString("CATEGORY_NAME"));
                    m.put("name", rs.getString("NAME"));
                    m.put("description", rs.getString("DESCRIPTION"));
                    m.put("maxProficiency", rs.getInt("MAX_PROFICIENCY"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    public List<Map<String, Object>> listRoles(String search, String category, String level, boolean includeInactive) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT r.ROLE_ID, r.NAME, r.CATEGORY, r.EXPERIENCE_LEVEL, r.DESCRIPTION,
                   r.STATUS, r.CURRENT_VERSION,
                   (SELECT COUNT(*) FROM NH_ROLE_SKILL_MAPPINGS m
                     WHERE m.ROLE_ID = r.ROLE_ID AND m.ROLE_VERSION = r.CURRENT_VERSION AND m.REQUIRED_LEVEL > 0) AS ACTIVE_SKILL_COUNT,
                   (SELECT NVL(SUM(m.WEIGHT), 0) FROM NH_ROLE_SKILL_MAPPINGS m
                     WHERE m.ROLE_ID = r.ROLE_ID AND m.ROLE_VERSION = r.CURRENT_VERSION AND m.REQUIRED_LEVEL > 0) AS TOTAL_WEIGHT
              FROM NH_JOB_ROLES r
             WHERE 1=1
            """);
        List<Object> params = new ArrayList<>();
        if (!includeInactive) {
            sql.append(" AND r.STATUS = 'ACTIVE'");
        }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(r.NAME) LIKE ? OR LOWER(r.DESCRIPTION) LIKE ?)");
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(like);
            params.add(like);
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND LOWER(r.CATEGORY) = LOWER(?)");
            params.add(category.trim());
        }
        if (level != null && !level.isBlank()) {
            sql.append(" AND UPPER(r.EXPERIENCE_LEVEL) = UPPER(?)");
            params.add(level.trim());
        }
        sql.append(" ORDER BY r.ROLE_ID");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("roleId", rs.getLong("ROLE_ID"));
                    m.put("name", rs.getString("NAME"));
                    m.put("category", rs.getString("CATEGORY"));
                    m.put("experienceLevel", rs.getString("EXPERIENCE_LEVEL"));
                    m.put("description", rs.getString("DESCRIPTION"));
                    m.put("status", rs.getString("STATUS"));
                    m.put("currentVersion", rs.getInt("CURRENT_VERSION"));
                    m.put("activeSkillCount", rs.getInt("ACTIVE_SKILL_COUNT"));
                    m.put("totalWeight", rs.getDouble("TOTAL_WEIGHT"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    public Optional<Map<String, Object>> getRoleDetail(long roleId, Integer version) throws SQLException {
        String roleSql = "SELECT ROLE_ID, NAME, CATEGORY, EXPERIENCE_LEVEL, DESCRIPTION, STATUS, CURRENT_VERSION FROM NH_JOB_ROLES WHERE ROLE_ID = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            Map<String, Object> role = new LinkedHashMap<>();
            int targetVersion;
            try (PreparedStatement ps = conn.prepareStatement(roleSql)) {
                ps.setLong(1, roleId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return Optional.empty();
                    int current = rs.getInt("CURRENT_VERSION");
                    targetVersion = version == null ? current : version;
                    role.put("roleId", rs.getLong("ROLE_ID"));
                    role.put("name", rs.getString("NAME"));
                    role.put("category", rs.getString("CATEGORY"));
                    role.put("experienceLevel", rs.getString("EXPERIENCE_LEVEL"));
                    role.put("description", rs.getString("DESCRIPTION"));
                    role.put("status", rs.getString("STATUS"));
                    role.put("currentVersion", current);
                    role.put("selectedVersion", targetVersion);
                }
            }
            role.put("skills", listRoleSkillMappings(conn, roleId, targetVersion));
            role.put("versions", listRoleVersions(conn, roleId));
            return Optional.of(role);
        }
    }

    public List<Map<String, Object>> listRoleSkillMappings(long roleId, int version) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            return listRoleSkillMappings(conn, roleId, version);
        }
    }

    private List<Map<String, Object>> listRoleSkillMappings(Connection conn, long roleId, int version) throws SQLException {
        String sql = """
            SELECT m.MAPPING_ID, m.SKILL_ID, s.NAME AS SKILL_NAME, c.NAME AS CATEGORY_NAME,
                   m.REQUIRED_LEVEL, m.WEIGHT, m.IMPORTANCE, m.ROLE_VERSION
              FROM NH_ROLE_SKILL_MAPPINGS m
              JOIN NH_SKILLS s ON s.SKILL_ID = m.SKILL_ID
              JOIN NH_SKILL_CATEGORIES c ON c.CATEGORY_ID = s.CATEGORY_ID
             WHERE m.ROLE_ID = ? AND m.ROLE_VERSION = ?
             ORDER BY m.WEIGHT DESC, s.NAME
            """;
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roleId);
            ps.setInt(2, version);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("mappingId", rs.getLong("MAPPING_ID"));
                    m.put("skillId", rs.getLong("SKILL_ID"));
                    m.put("skillName", rs.getString("SKILL_NAME"));
                    m.put("categoryName", rs.getString("CATEGORY_NAME"));
                    m.put("requiredLevel", rs.getInt("REQUIRED_LEVEL"));
                    m.put("weight", rs.getDouble("WEIGHT"));
                    m.put("importance", rs.getString("IMPORTANCE"));
                    m.put("roleVersion", rs.getInt("ROLE_VERSION"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    private List<Map<String, Object>> listRoleVersions(Connection conn, long roleId) throws SQLException {
        String sql = "SELECT VERSION_ID, VERSION_NUMBER, CHANGE_SUMMARY, SNAPSHOT_JSON, CREATED_AT FROM NH_JOB_ROLE_VERSIONS WHERE ROLE_ID = ? ORDER BY VERSION_NUMBER DESC";
        List<Map<String, Object>> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("versionId", rs.getLong("VERSION_ID"));
                    m.put("versionNumber", rs.getInt("VERSION_NUMBER"));
                    m.put("changeSummary", rs.getString("CHANGE_SUMMARY"));
                    m.put("snapshotJson", rs.getString("SNAPSHOT_JSON"));
                    Timestamp ts = rs.getTimestamp("CREATED_AT");
                    m.put("createdAt", ts == null ? null : ts.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    public List<Map<String, Object>> listDependencies() throws SQLException {
        String sql = """
            SELECT d.DEPENDENCY_ID, d.SKILL_ID, s1.NAME AS SKILL_NAME,
                   d.PREREQUISITE_ID, s2.NAME AS PREREQUISITE_NAME,
                   d.STRENGTH, d.RATIONALE
              FROM NH_SKILL_DEPENDENCIES d
              JOIN NH_SKILLS s1 ON s1.SKILL_ID = d.SKILL_ID
              JOIN NH_SKILLS s2 ON s2.SKILL_ID = d.PREREQUISITE_ID
             ORDER BY s2.NAME, s1.NAME
            """;
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("dependencyId", rs.getLong("DEPENDENCY_ID"));
                m.put("skillId", rs.getLong("SKILL_ID"));
                m.put("skillName", rs.getString("SKILL_NAME"));
                m.put("prerequisiteId", rs.getLong("PREREQUISITE_ID"));
                m.put("prerequisiteName", rs.getString("PREREQUISITE_NAME"));
                m.put("strength", rs.getString("STRENGTH"));
                m.put("rationale", rs.getString("RATIONALE"));
                list.add(m);
            }
        }
        return list;
    }

    public List<GraphCycleUtil.Edge> listDependencyEdges() throws SQLException {
        String sql = "SELECT SKILL_ID, PREREQUISITE_ID FROM NH_SKILL_DEPENDENCIES";
        List<GraphCycleUtil.Edge> edges = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                edges.add(new GraphCycleUtil.Edge(rs.getLong(1), rs.getLong(2)));
            }
        }
        return edges;
    }

    public List<JdExtractorUtil.DictionaryEntry> loadSkillDictionary() throws SQLException {
        String sql = """
            SELECT s.SKILL_ID, s.NAME AS SKILL_NAME, c.NAME AS CATEGORY_NAME, s.NAME AS TERM
              FROM NH_SKILLS s JOIN NH_SKILL_CATEGORIES c ON c.CATEGORY_ID = s.CATEGORY_ID
            UNION ALL
            SELECT s.SKILL_ID, s.NAME AS SKILL_NAME, c.NAME AS CATEGORY_NAME, a.ALIAS_TERM AS TERM
              FROM NH_SKILL_ALIASES a
              JOIN NH_SKILLS s ON s.SKILL_ID = a.SKILL_ID
              JOIN NH_SKILL_CATEGORIES c ON c.CATEGORY_ID = s.CATEGORY_ID
            """;
        List<JdExtractorUtil.DictionaryEntry> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new JdExtractorUtil.DictionaryEntry(
                    rs.getLong("SKILL_ID"),
                    rs.getString("SKILL_NAME"),
                    rs.getString("CATEGORY_NAME"),
                    rs.getString("TERM")
                ));
            }
        }
        return list;
    }

    // Admin CRUD writes
    public long createCategory(String name, String description, int order) throws SQLException {
        String sql = "INSERT INTO NH_SKILL_CATEGORIES (CATEGORY_ID, NAME, DESCRIPTION, DISPLAY_ORDER) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_SKILL_CATEGORIES");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                ps.setString(2, name);
                ps.setString(3, description);
                ps.setInt(4, order);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public long createSkill(long categoryId, String name, String description, int maxProf) throws SQLException {
        String sql = "INSERT INTO NH_SKILLS (SKILL_ID, CATEGORY_ID, NAME, DESCRIPTION, MAX_PROFICIENCY) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_SKILLS");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                ps.setLong(2, categoryId);
                ps.setString(3, name);
                ps.setString(4, description);
                ps.setInt(5, maxProf);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public boolean deleteSkill(long skillId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM NH_SKILLS WHERE SKILL_ID = ?")) {
            ps.setLong(1, skillId);
            return ps.executeUpdate() > 0;
        }
    }

    public long createDependency(long skillId, long prerequisiteId, String strength, String rationale) throws SQLException {
        String sql = "INSERT INTO NH_SKILL_DEPENDENCIES (DEPENDENCY_ID, SKILL_ID, PREREQUISITE_ID, STRENGTH, RATIONALE) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_SKILL_DEPENDENCIES");
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                ps.setLong(2, skillId);
                ps.setLong(3, prerequisiteId);
                ps.setString(4, strength);
                ps.setString(5, rationale);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public boolean deleteDependency(long dependencyId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM NH_SKILL_DEPENDENCIES WHERE DEPENDENCY_ID = ?")) {
            ps.setLong(1, dependencyId);
            return ps.executeUpdate() > 0;
        }
    }

    public long createRoleWithV1(String name, String category, String level, String description, long actorUserId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long roleId = nextSeq(conn, "SEQ_NH_JOB_ROLES");
                long verId = nextSeq(conn, "SEQ_NH_JOB_ROLE_VERSIONS");
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_JOB_ROLES (ROLE_ID, NAME, CATEGORY, EXPERIENCE_LEVEL, DESCRIPTION, STATUS, CURRENT_VERSION) VALUES (?, ?, ?, ?, ?, 'ACTIVE', 1)")) {
                    ps.setLong(1, roleId);
                    ps.setString(2, name);
                    ps.setString(3, category);
                    ps.setString(4, level);
                    ps.setString(5, description);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_JOB_ROLE_VERSIONS (VERSION_ID, ROLE_ID, VERSION_NUMBER, CHANGE_SUMMARY, SNAPSHOT_JSON, CREATED_BY) VALUES (?, ?, 1, 'Initial role version created', ?, ?)")) {
                    ps.setLong(1, verId);
                    ps.setLong(2, roleId);
                    ps.setString(3, "{\"version\":1,\"skills\":0}");
                    ps.setLong(4, actorUserId);
                    ps.executeUpdate();
                }
                conn.commit();
                return roleId;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public int createNewRoleVersion(long roleId, String summary, long actorUserId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int current;
                try (PreparedStatement ps = conn.prepareStatement("SELECT CURRENT_VERSION FROM NH_JOB_ROLES WHERE ROLE_ID = ? FOR UPDATE")) {
                    ps.setLong(1, roleId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("ROLE_NOT_FOUND");
                        current = rs.getInt(1);
                    }
                }
                int next = current + 1;
                // Copy mappings from previous version so history stays immutable
                String copySql = """
                    INSERT INTO NH_ROLE_SKILL_MAPPINGS (MAPPING_ID, ROLE_ID, ROLE_VERSION, SKILL_ID, REQUIRED_LEVEL, WEIGHT, IMPORTANCE)
                    SELECT SEQ_NH_ROLE_SKILL_MAPPINGS.NEXTVAL, ROLE_ID, ?, SKILL_ID, REQUIRED_LEVEL, WEIGHT, IMPORTANCE
                      FROM NH_ROLE_SKILL_MAPPINGS
                     WHERE ROLE_ID = ? AND ROLE_VERSION = ?
                    """;
                int copied;
                try (PreparedStatement ps = conn.prepareStatement(copySql)) {
                    ps.setInt(1, next);
                    ps.setLong(2, roleId);
                    ps.setInt(3, current);
                    copied = ps.executeUpdate();
                }
                long verId = nextSeq(conn, "SEQ_NH_JOB_ROLE_VERSIONS");
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_JOB_ROLE_VERSIONS (VERSION_ID, ROLE_ID, VERSION_NUMBER, CHANGE_SUMMARY, SNAPSHOT_JSON, CREATED_BY) VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setLong(1, verId);
                    ps.setLong(2, roleId);
                    ps.setInt(3, next);
                    ps.setString(4, summary);
                    ps.setString(5, "{\"version\":" + next + ",\"copiedMappings\":" + copied + "}");
                    ps.setLong(6, actorUserId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE NH_JOB_ROLES SET CURRENT_VERSION = ?, UPDATED_AT = SYSTIMESTAMP WHERE ROLE_ID = ?")) {
                    ps.setInt(1, next);
                    ps.setLong(2, roleId);
                    ps.executeUpdate();
                }
                conn.commit();
                return next;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public void upsertRoleSkillMapping(long roleId, int roleVersion, long skillId, int requiredLevel, double weight, String importance) throws SQLException {
        String sql = """
            MERGE INTO NH_ROLE_SKILL_MAPPINGS dst
            USING (SELECT ? AS ROLE_ID, ? AS ROLE_VERSION, ? AS SKILL_ID FROM DUAL) src
               ON (dst.ROLE_ID = src.ROLE_ID AND dst.ROLE_VERSION = src.ROLE_VERSION AND dst.SKILL_ID = src.SKILL_ID)
            WHEN MATCHED THEN
              UPDATE SET dst.REQUIRED_LEVEL = ?, dst.WEIGHT = ?, dst.IMPORTANCE = ?, dst.UPDATED_AT = SYSTIMESTAMP
            WHEN NOT MATCHED THEN
              INSERT (MAPPING_ID, ROLE_ID, ROLE_VERSION, SKILL_ID, REQUIRED_LEVEL, WEIGHT, IMPORTANCE)
              VALUES (SEQ_NH_ROLE_SKILL_MAPPINGS.NEXTVAL, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, roleId);
            ps.setInt(2, roleVersion);
            ps.setLong(3, skillId);
            ps.setInt(4, requiredLevel);
            ps.setDouble(5, weight);
            ps.setString(6, importance);
            ps.setLong(7, roleId);
            ps.setInt(8, roleVersion);
            ps.setLong(9, skillId);
            ps.setInt(10, requiredLevel);
            ps.setDouble(11, weight);
            ps.setString(12, importance);
            ps.executeUpdate();
        }
    }

    private long nextSeq(Connection conn, String seq) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT " + seq + ".NEXTVAL FROM DUAL");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
