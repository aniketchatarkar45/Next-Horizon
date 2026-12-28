package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;

import java.sql.*;
import java.util.*;

public class LearningDao {
    public List<Map<String, Object>> listResources(String search, Long skillId, String category, String difficulty) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT r.RESOURCE_ID, r.SKILL_ID, s.NAME AS SKILL_NAME, r.CATEGORY,
                   r.TITLE, r.PROVIDER, r.RESOURCE_URL, r.DIFFICULTY,
                   r.ESTIMATED_HOURS, r.DESCRIPTION
              FROM NH_LEARNING_RESOURCES r
              JOIN NH_SKILLS s ON s.SKILL_ID = r.SKILL_ID
             WHERE 1=1
            """);
        List<Object> params = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(r.TITLE) LIKE ? OR LOWER(NVL(r.DESCRIPTION,'')) LIKE ? OR LOWER(s.NAME) LIKE ?)");
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(like); params.add(like); params.add(like);
        }
        if (skillId != null) { sql.append(" AND r.SKILL_ID = ?"); params.add(skillId); }
        if (category != null && !category.isBlank()) { sql.append(" AND LOWER(r.CATEGORY) = LOWER(?)"); params.add(category.trim()); }
        if (difficulty != null && !difficulty.isBlank()) { sql.append(" AND UPPER(r.DIFFICULTY) = UPPER(?)"); params.add(difficulty.trim()); }
        sql.append(" ORDER BY s.NAME, r.TITLE");

        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("resourceId", rs.getLong("RESOURCE_ID"));
                    m.put("skillId", rs.getLong("SKILL_ID"));
                    m.put("skillName", rs.getString("SKILL_NAME"));
                    m.put("category", rs.getString("CATEGORY"));
                    m.put("title", rs.getString("TITLE"));
                    m.put("provider", rs.getString("PROVIDER"));
                    m.put("resourceUrl", rs.getString("RESOURCE_URL"));
                    m.put("difficulty", rs.getString("DIFFICULTY"));
                    m.put("estimatedHours", rs.getDouble("ESTIMATED_HOURS"));
                    m.put("description", rs.getString("DESCRIPTION"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    public long createResource(long skillId, String category, String title, String provider, String url, String difficulty, double hours, String description) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id = nextSeq(conn, "SEQ_NH_LEARNING_RESOURCES");
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO NH_LEARNING_RESOURCES (RESOURCE_ID, SKILL_ID, CATEGORY, TITLE, PROVIDER, RESOURCE_URL, DIFFICULTY, ESTIMATED_HOURS, DESCRIPTION) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, id);
                ps.setLong(2, skillId);
                ps.setString(3, category);
                ps.setString(4, title);
                ps.setString(5, provider);
                ps.setString(6, url);
                ps.setString(7, difficulty);
                ps.setDouble(8, hours);
                ps.setString(9, description);
                ps.executeUpdate();
            }
            return id;
        }
    }

    public boolean deleteResource(long resourceId) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM NH_LEARNING_RESOURCES WHERE RESOURCE_ID = ?")) {
            ps.setLong(1, resourceId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Map<String, Object>> listRoadmaps(long userId) throws SQLException {
        String rmSql = """
            SELECT rm.ROADMAP_ID, rm.ROLE_ID, r.NAME AS ROLE_NAME, rm.ROLE_VERSION,
                   rm.TITLE, rm.OBJECTIVE, rm.PROGRESS_PERCENT, rm.CREATED_AT, rm.UPDATED_AT
              FROM NH_ROADMAPS rm
              JOIN NH_JOB_ROLES r ON r.ROLE_ID = rm.ROLE_ID
             WHERE rm.USER_ID = ?
             ORDER BY rm.CREATED_AT DESC
            """;
        String taskSql = """
            SELECT t.TASK_ID, t.SKILL_ID, s.NAME AS SKILL_NAME, t.RESOURCE_ID, res.TITLE AS RESOURCE_TITLE, res.RESOURCE_URL,
                   t.TITLE, t.DESCRIPTION, t.PRIORITY, t.ESTIMATED_HOURS, t.STATUS, t.PROGRESS_PERCENT, t.SORT_ORDER, t.DUE_DATE
              FROM NH_ROADMAP_TASKS t
              JOIN NH_SKILLS s ON s.SKILL_ID = t.SKILL_ID
              LEFT JOIN NH_LEARNING_RESOURCES res ON res.RESOURCE_ID = t.RESOURCE_ID
             WHERE t.ROADMAP_ID = ?
             ORDER BY t.SORT_ORDER, t.TASK_ID
            """;

        List<Map<String, Object>> roadmaps = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(rmSql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long rmId = rs.getLong("ROADMAP_ID");
                    Map<String, Object> rm = new LinkedHashMap<>();
                    rm.put("roadmapId", rmId);
                    rm.put("roleId", rs.getLong("ROLE_ID"));
                    rm.put("roleName", rs.getString("ROLE_NAME"));
                    rm.put("roleVersion", rs.getInt("ROLE_VERSION"));
                    rm.put("title", rs.getString("TITLE"));
                    rm.put("objective", rs.getString("OBJECTIVE"));
                    rm.put("progressPercent", rs.getDouble("PROGRESS_PERCENT"));
                    Timestamp c = rs.getTimestamp("CREATED_AT");
                    rm.put("createdAt", c == null ? null : c.toInstant().toString());
                    List<Map<String, Object>> tasks = new ArrayList<>();
                    try (PreparedStatement tps = conn.prepareStatement(taskSql)) {
                        tps.setLong(1, rmId);
                        try (ResultSet trs = tps.executeQuery()) {
                            while (trs.next()) {
                                Map<String, Object> t = new LinkedHashMap<>();
                                t.put("taskId", trs.getLong("TASK_ID"));
                                t.put("skillId", trs.getLong("SKILL_ID"));
                                t.put("skillName", trs.getString("SKILL_NAME"));
                                long resId = trs.getLong("RESOURCE_ID");
                                t.put("resourceId", trs.wasNull() ? null : resId);
                                t.put("resourceTitle", trs.getString("RESOURCE_TITLE"));
                                t.put("resourceUrl", trs.getString("RESOURCE_URL"));
                                t.put("title", trs.getString("TITLE"));
                                t.put("description", trs.getString("DESCRIPTION"));
                                t.put("priority", trs.getString("PRIORITY"));
                                t.put("estimatedHours", trs.getDouble("ESTIMATED_HOURS"));
                                t.put("status", trs.getString("STATUS"));
                                t.put("progressPercent", trs.getDouble("PROGRESS_PERCENT"));
                                t.put("sortOrder", trs.getInt("SORT_ORDER"));
                                java.sql.Date due = trs.getDate("DUE_DATE");
                                t.put("dueDate", due == null ? null : due.toLocalDate().toString());
                                tasks.add(t);
                            }
                        }
                    }
                    rm.put("tasks", tasks);
                    roadmaps.add(rm);
                }
            }
        }
        return roadmaps;
    }

    public long createRoadmapWithTasks(long userId, long roleId, int roleVersion, String title, String objective, List<Map<String, Object>> tasks) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long roadmapId = nextSeq(conn, "SEQ_NH_ROADMAPS");
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_ROADMAPS (ROADMAP_ID, USER_ID, ROLE_ID, ROLE_VERSION, TITLE, OBJECTIVE, PROGRESS_PERCENT) VALUES (?, ?, ?, ?, ?, ?, 0)")) {
                    ps.setLong(1, roadmapId);
                    ps.setLong(2, userId);
                    ps.setLong(3, roleId);
                    ps.setInt(4, roleVersion);
                    ps.setString(5, title);
                    ps.setString(6, objective);
                    ps.executeUpdate();
                }
                int order = 1;
                for (Map<String, Object> t : tasks) {
                    try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO NH_ROADMAP_TASKS (TASK_ID, ROADMAP_ID, SKILL_ID, RESOURCE_ID, TITLE, DESCRIPTION, PRIORITY, ESTIMATED_HOURS, STATUS, PROGRESS_PERCENT, SORT_ORDER) VALUES (SEQ_NH_ROADMAP_TASKS.NEXTVAL, ?, ?, ?, ?, ?, ?, ?, 'NOT_STARTED', 0, ?)")) {
                        ps.setLong(1, roadmapId);
                        ps.setLong(2, (Long) t.get("skillId"));
                        Long resId = (Long) t.get("resourceId");
                        if (resId == null) ps.setNull(3, Types.BIGINT); else ps.setLong(3, resId);
                        ps.setString(4, (String) t.get("title"));
                        ps.setString(5, (String) t.get("description"));
                        ps.setString(6, (String) t.get("priority"));
                        ps.setDouble(7, (Double) t.get("estimatedHours"));
                        ps.setInt(8, order++);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return roadmapId;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public boolean updateTaskOwned(long userId, long taskId, String title, String description, String priority, String status, double progressPercent, int sortOrder) throws SQLException {
        String ownSql = """
            SELECT t.ROADMAP_ID
              FROM NH_ROADMAP_TASKS t
              JOIN NH_ROADMAPS rm ON rm.ROADMAP_ID = t.ROADMAP_ID
             WHERE t.TASK_ID = ? AND rm.USER_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long roadmapId;
                try (PreparedStatement ps = conn.prepareStatement(ownSql)) {
                    ps.setLong(1, taskId);
                    ps.setLong(2, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        roadmapId = rs.getLong("ROADMAP_ID");
                    }
                }
                double normalizedProgress = "COMPLETED".equals(status) ? 100.0 : ("NOT_STARTED".equals(status) ? 0.0 : Math.max(0.0, Math.min(99.0, progressPercent)));
                try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE NH_ROADMAP_TASKS SET TITLE = ?, DESCRIPTION = ?, PRIORITY = ?, STATUS = ?, PROGRESS_PERCENT = ?, SORT_ORDER = ?, COMPLETED_AT = CASE WHEN ? = 'COMPLETED' THEN SYSTIMESTAMP ELSE NULL END, UPDATED_AT = SYSTIMESTAMP WHERE TASK_ID = ?")) {
                    ps.setString(1, title);
                    ps.setString(2, description);
                    ps.setString(3, priority);
                    ps.setString(4, status);
                    ps.setDouble(5, normalizedProgress);
                    ps.setInt(6, sortOrder);
                    ps.setString(7, status);
                    ps.setLong(8, taskId);
                    ps.executeUpdate();
                }
                recalculateRoadmapProgress(conn, roadmapId);
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public boolean reorderTasksOwned(long userId, long roadmapId, List<Long> orderedTaskIds) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement chk = conn.prepareStatement("SELECT 1 FROM NH_ROADMAPS WHERE ROADMAP_ID = ? AND USER_ID = ?")) {
                    chk.setLong(1, roadmapId);
                    chk.setLong(2, userId);
                    try (ResultSet rs = chk.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }
                try (PreparedStatement upd = conn.prepareStatement("UPDATE NH_ROADMAP_TASKS SET SORT_ORDER = ?, UPDATED_AT = SYSTIMESTAMP WHERE TASK_ID = ? AND ROADMAP_ID = ?")) {
                    int order = 1;
                    for (Long tid : orderedTaskIds) {
                        upd.setInt(1, order++);
                        upd.setLong(2, tid);
                        upd.setLong(3, roadmapId);
                        upd.addBatch();
                    }
                    upd.executeBatch();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private void recalculateRoadmapProgress(Connection conn, long roadmapId) throws SQLException {
        String avgSql = "SELECT NVL(ROUND(AVG(PROGRESS_PERCENT), 2), 0) FROM NH_ROADMAP_TASKS WHERE ROADMAP_ID = ?";
        double avg;
        try (PreparedStatement ps = conn.prepareStatement(avgSql)) {
            ps.setLong(1, roadmapId);
            try (ResultSet rs = ps.executeQuery()) {
                avg = rs.next() ? rs.getDouble(1) : 0.0;
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE NH_ROADMAPS SET PROGRESS_PERCENT = ?, UPDATED_AT = SYSTIMESTAMP WHERE ROADMAP_ID = ?")) {
            ps.setDouble(1, avg);
            ps.setLong(2, roadmapId);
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
