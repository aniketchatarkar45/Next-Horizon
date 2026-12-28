package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;

import java.sql.*;
import java.time.Instant;
import java.util.*;

public class UserDao {
    public record UserRow(long userId, String email, String passwordHash, String role, boolean active, String fullName) {
    }

    public int countAdmins() throws SQLException {
        String sql = "SELECT COUNT(*) FROM NH_USERS WHERE ROLE = 'ADMIN'";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public boolean isAdminBootstrapAvailable() throws SQLException {
        String sql = "SELECT ADMIN_INITIALIZED FROM NH_SYSTEM_BOOTSTRAP WHERE BOOTSTRAP_ID = 1";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getInt("ADMIN_INITIALIZED") == 1) {
                return false;
            }
        }
        return countAdmins() == 0;
    }

    public boolean emailExists(String email) throws SQLException {
        String sql = "SELECT 1 FROM NH_USERS WHERE LOWER(EMAIL) = LOWER(?)";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Optional<UserRow> findByEmail(String email) throws SQLException {
        String sql = """
            SELECT u.USER_ID, u.EMAIL, u.PASSWORD_HASH, u.ROLE, u.IS_ACTIVE, p.FULL_NAME
              FROM NH_USERS u
              LEFT JOIN NH_USER_PROFILES p ON p.USER_ID = u.USER_ID
             WHERE LOWER(u.EMAIL) = LOWER(?)
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new UserRow(
                    rs.getLong("USER_ID"),
                    rs.getString("EMAIL"),
                    rs.getString("PASSWORD_HASH"),
                    rs.getString("ROLE"),
                    rs.getInt("IS_ACTIVE") == 1,
                    rs.getString("FULL_NAME")
                ));
            }
        }
    }

    public Optional<Map<String, Object>> getProfileByUserId(long userId) throws SQLException {
        String sql = """
            SELECT u.USER_ID, u.EMAIL, u.ROLE, u.CREATED_AT,
                   p.FULL_NAME, p.PHONE, p.LOCATION, p.QUALIFICATION,
                   p.COLLEGE_UNIVERSITY, p.GRADUATION_YEAR, p.BIO,
                   p.AVATAR_URL, p.GITHUB_URL, p.LINKEDIN_URL, p.PORTFOLIO_URL,
                   p.TARGET_ROLE_ID, r.NAME AS TARGET_ROLE_NAME
              FROM NH_USERS u
              LEFT JOIN NH_USER_PROFILES p ON p.USER_ID = u.USER_ID
              LEFT JOIN NH_JOB_ROLES r ON r.ROLE_ID = p.TARGET_ROLE_ID
             WHERE u.USER_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("userId", rs.getLong("USER_ID"));
                m.put("email", rs.getString("EMAIL"));
                m.put("role", rs.getString("ROLE"));
                m.put("fullName", rs.getString("FULL_NAME"));
                m.put("phone", rs.getString("PHONE"));
                m.put("location", rs.getString("LOCATION"));
                m.put("qualification", rs.getString("QUALIFICATION"));
                m.put("collegeUniversity", rs.getString("COLLEGE_UNIVERSITY"));
                int gradYear = rs.getInt("GRADUATION_YEAR");
                m.put("graduationYear", rs.wasNull() ? null : gradYear);
                m.put("bio", rs.getString("BIO"));
                m.put("avatarUrl", rs.getString("AVATAR_URL"));
                m.put("githubUrl", rs.getString("GITHUB_URL"));
                m.put("linkedinUrl", rs.getString("LINKEDIN_URL"));
                m.put("portfolioUrl", rs.getString("PORTFOLIO_URL"));
                long roleId = rs.getLong("TARGET_ROLE_ID");
                m.put("targetRoleId", rs.wasNull() ? null : roleId);
                m.put("targetRoleName", rs.getString("TARGET_ROLE_NAME"));
                Timestamp created = rs.getTimestamp("CREATED_AT");
                m.put("createdAt", created == null ? null : created.toInstant().toString());
                return Optional.of(m);
            }
        }
    }

    /**
     * Transactional user + profile creation.
     * Role is strictly passed by AuthService: public registration ALWAYS passes 'USER'.
     */
    public long createUser(String email, String passwordHash, String fullName, String role) throws SQLException {
        String userSeqSql = "SELECT SEQ_NH_USERS.NEXTVAL FROM DUAL";
        String profSeqSql = "SELECT SEQ_NH_USER_PROFILES.NEXTVAL FROM DUAL";
        String insertUser = "INSERT INTO NH_USERS (USER_ID, EMAIL, PASSWORD_HASH, ROLE, IS_ACTIVE) VALUES (?, ?, ?, ?, 1)";
        String insertProf = "INSERT INTO NH_USER_PROFILES (PROFILE_ID, USER_ID, FULL_NAME) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Atomic database-level guard: lock the always-present singleton bootstrap row (BOOTSTRAP_ID = 1).
                // Under Oracle READ COMMITTED MVCC, locking a non-existent row in NH_USERS locks zero rows.
                if ("ADMIN".equals(role)) {
                    ensureAndLockBootstrapSingleton(conn);
                }
                long userId = nextVal(conn, userSeqSql);
                long profileId = nextVal(conn, profSeqSql);
                try (PreparedStatement ps = conn.prepareStatement(insertUser)) {
                    ps.setLong(1, userId);
                    ps.setString(2, email.toLowerCase(Locale.ROOT));
                    ps.setString(3, passwordHash);
                    ps.setString(4, role);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(insertProf)) {
                    ps.setLong(1, profileId);
                    ps.setLong(2, userId);
                    ps.setString(3, fullName);
                    ps.executeUpdate();
                }
                if ("ADMIN".equals(role)) {
                    try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE NH_SYSTEM_BOOTSTRAP SET ADMIN_INITIALIZED = 1, ADMIN_USER_ID = ?, INITIALIZED_AT = SYSTIMESTAMP "
                        + "WHERE BOOTSTRAP_ID = 1 AND ADMIN_INITIALIZED = 0")) {
                        upd.setLong(1, userId);
                        if (upd.executeUpdate() != 1) {
                            conn.rollback();
                            throw new IllegalStateException("ADMIN_ALREADY_EXISTS");
                        }
                    }
                }
                conn.commit();
                return userId;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Acquires an exclusive row lock on NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID = 1).
     * If the singleton row was not pre-seeded, inserts it transactionally; concurrent
     * inserts are serialized by PK_NH_SYS_BOOTSTRAP.
     */
    private void ensureAndLockBootstrapSingleton(Connection conn) throws SQLException {
        String lockSql = "SELECT ADMIN_INITIALIZED FROM NH_SYSTEM_BOOTSTRAP WHERE BOOTSTRAP_ID = 1 FOR UPDATE";
        boolean rowFound = false;
        int initialized = 0;

        try (PreparedStatement lock = conn.prepareStatement(lockSql);
             ResultSet rs = lock.executeQuery()) {
            if (rs.next()) {
                rowFound = true;
                initialized = rs.getInt("ADMIN_INITIALIZED");
            }
        }

        if (!rowFound) {
            try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID, ADMIN_INITIALIZED) VALUES (1, 0)")) {
                ins.executeUpdate();
            } catch (SQLIntegrityConstraintViolationException concurrentInsert) {
                // Another transaction inserted BOOTSTRAP_ID = 1 first; re-select FOR UPDATE to wait for its commit/rollback.
            }
            try (PreparedStatement lock = conn.prepareStatement(lockSql);
                 ResultSet rs = lock.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalStateException("BOOTSTRAP_ROW_UNAVAILABLE");
                }
                initialized = rs.getInt("ADMIN_INITIALIZED");
            }
        }

        if (initialized == 1) {
            throw new IllegalStateException("ADMIN_ALREADY_EXISTS");
        }

        // Secondary invariant check under the held singleton lock
        try (PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM NH_USERS WHERE ROLE = 'ADMIN'");
             ResultSet rs = check.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                throw new IllegalStateException("ADMIN_ALREADY_EXISTS");
            }
        }
    }

    public void updateLastLogin(long userId) throws SQLException {
        String sql = "UPDATE NH_USERS SET LAST_LOGIN_AT = SYSTIMESTAMP, UPDATED_AT = SYSTIMESTAMP WHERE USER_ID = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    public void updateProfile(long userId, Map<String, Object> fields) throws SQLException {
        String sql = """
            UPDATE NH_USER_PROFILES
               SET FULL_NAME = ?,
                   PHONE = ?,
                   LOCATION = ?,
                   QUALIFICATION = ?,
                   COLLEGE_UNIVERSITY = ?,
                   GRADUATION_YEAR = ?,
                   BIO = ?,
                   AVATAR_URL = ?,
                   GITHUB_URL = ?,
                   LINKEDIN_URL = ?,
                   PORTFOLIO_URL = ?,
                   TARGET_ROLE_ID = ?,
                   UPDATED_AT = SYSTIMESTAMP
             WHERE USER_ID = ?
            """;
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, (String) fields.get("fullName"));
            ps.setString(2, (String) fields.get("phone"));
            ps.setString(3, (String) fields.get("location"));
            ps.setString(4, (String) fields.get("qualification"));
            ps.setString(5, (String) fields.get("collegeUniversity"));
            Integer gradYear = (Integer) fields.get("graduationYear");
            if (gradYear == null) ps.setNull(6, Types.INTEGER); else ps.setInt(6, gradYear);
            ps.setString(7, (String) fields.get("bio"));
            ps.setString(8, (String) fields.get("avatarUrl"));
            ps.setString(9, (String) fields.get("githubUrl"));
            ps.setString(10, (String) fields.get("linkedinUrl"));
            ps.setString(11, (String) fields.get("portfolioUrl"));
            Long roleId = (Long) fields.get("targetRoleId");
            if (roleId == null) ps.setNull(12, Types.BIGINT); else ps.setLong(12, roleId);
            ps.setLong(13, userId);
            ps.executeUpdate();
        }
    }

    public void storePasswordResetToken(long userId, String tokenHash, Instant expiresAt) throws SQLException {
        String sql = "INSERT INTO NH_PASSWORD_RESETS (RESET_ID, USER_ID, TOKEN_HASH, EXPIRES_AT) VALUES (SEQ_NH_PASSWORD_RESETS.NEXTVAL, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, tokenHash);
            ps.setTimestamp(3, Timestamp.from(expiresAt));
            ps.executeUpdate();
        }
    }

    public void deletePasswordResetByTokenHash(String tokenHash) throws SQLException {
        String sql = "DELETE FROM NH_PASSWORD_RESETS WHERE TOKEN_HASH = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tokenHash);
            ps.executeUpdate();
        }
    }

    public boolean consumeResetTokenAndChangePassword(String tokenHash, String newPasswordHash) throws SQLException {
        String findSql = "SELECT RESET_ID, USER_ID FROM NH_PASSWORD_RESETS WHERE TOKEN_HASH = ? AND USED_AT IS NULL AND EXPIRES_AT > SYSTIMESTAMP";
        String markSql = "UPDATE NH_PASSWORD_RESETS SET USED_AT = SYSTIMESTAMP WHERE RESET_ID = ?";
        String updUser = "UPDATE NH_USERS SET PASSWORD_HASH = ?, UPDATED_AT = SYSTIMESTAMP WHERE USER_ID = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long resetId;
                long userId;
                try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                    ps.setString(1, tokenHash);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        resetId = rs.getLong("RESET_ID");
                        userId = rs.getLong("USER_ID");
                    }
                }
                try (PreparedStatement ps = conn.prepareStatement(markSql)) {
                    ps.setLong(1, resetId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(updUser)) {
                    ps.setString(1, newPasswordHash);
                    ps.setLong(2, userId);
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public Map<String, Object> listUsersAdmin(String search, int page, int pageSize) throws SQLException {
        String filter = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String where = filter.isEmpty() ? "" : " WHERE LOWER(u.EMAIL) LIKE ? OR LOWER(NVL(p.FULL_NAME,'')) LIKE ? ";
        String countSql = "SELECT COUNT(*) FROM NH_USERS u LEFT JOIN NH_USER_PROFILES p ON p.USER_ID = u.USER_ID" + where;
        String listSql = """
            SELECT u.USER_ID, u.EMAIL, u.ROLE, u.IS_ACTIVE, u.LAST_LOGIN_AT, u.CREATED_AT,
                   p.FULL_NAME, p.COLLEGE_UNIVERSITY, p.GRADUATION_YEAR
              FROM NH_USERS u
              LEFT JOIN NH_USER_PROFILES p ON p.USER_ID = u.USER_ID
            """ + where + " ORDER BY u.CREATED_AT DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            int total;
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                if (!filter.isEmpty()) {
                    String like = "%" + filter + "%";
                    ps.setString(1, like);
                    ps.setString(2, like);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    total = rs.next() ? rs.getInt(1) : 0;
                }
            }
            List<Map<String, Object>> items = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(listSql)) {
                int idx = 1;
                if (!filter.isEmpty()) {
                    String like = "%" + filter + "%";
                    ps.setString(idx++, like);
                    ps.setString(idx++, like);
                }
                ps.setInt(idx++, (page - 1) * pageSize);
                ps.setInt(idx, pageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("userId", rs.getLong("USER_ID"));
                        m.put("email", rs.getString("EMAIL"));
                        m.put("fullName", rs.getString("FULL_NAME"));
                        m.put("role", rs.getString("ROLE"));
                        m.put("active", rs.getInt("IS_ACTIVE") == 1);
                        m.put("collegeUniversity", rs.getString("COLLEGE_UNIVERSITY"));
                        int gy = rs.getInt("GRADUATION_YEAR");
                        m.put("graduationYear", rs.wasNull() ? null : gy);
                        Timestamp last = rs.getTimestamp("LAST_LOGIN_AT");
                        m.put("lastLoginAt", last == null ? null : last.toInstant().toString());
                        Timestamp created = rs.getTimestamp("CREATED_AT");
                        m.put("createdAt", created == null ? null : created.toInstant().toString());
                        items.add(m);
                    }
                }
            }
            return Map.of("items", items, "total", total, "page", page, "pageSize", pageSize);
        }
    }

    public boolean setUserActive(long userId, boolean active) throws SQLException {
        String sql = "UPDATE NH_USERS SET IS_ACTIVE = ?, UPDATED_AT = SYSTIMESTAMP WHERE USER_ID = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, active ? 1 : 0);
            ps.setLong(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private long nextVal(Connection conn, String seqSql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(seqSql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
