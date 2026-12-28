package com.nexthorizon.dao;

import com.nexthorizon.config.DatabaseConnectionPool;
import com.nexthorizon.util.SkillMathUtil;

import java.sql.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Assessment & Interview Bank DAO (Module 5).
 * Strictly strips IS_CORRECT from all pre-submission queries.
 */
public class AssessmentDao {
    public List<Map<String, Object>> listAssessments(Long userId) throws SQLException {
        String sql = """
            SELECT a.ASSESSMENT_ID, a.TITLE, a.ROLE_ID, r.NAME AS ROLE_NAME,
                   a.SKILL_ID, s.NAME AS SKILL_NAME, a.TOPIC, a.DIFFICULTY,
                   a.TIME_LIMIT_MINUTES, a.PASSING_PERCENT, a.DESCRIPTION, a.IS_ACTIVE,
                   (SELECT COUNT(*) FROM NH_MCQ_QUESTIONS q WHERE q.ASSESSMENT_ID = a.ASSESSMENT_ID) AS QUESTION_COUNT,
                   (SELECT MAX(att.SCORE_PERCENT) FROM NH_ASSESSMENT_ATTEMPTS att
                     WHERE att.ASSESSMENT_ID = a.ASSESSMENT_ID AND att.USER_ID = ? AND att.STATUS = 'SUBMITTED') AS BEST_SCORE
              FROM NH_ASSESSMENTS a
              LEFT JOIN NH_JOB_ROLES r ON r.ROLE_ID = a.ROLE_ID
              LEFT JOIN NH_SKILLS s ON s.SKILL_ID = a.SKILL_ID
             WHERE a.IS_ACTIVE = 1
             ORDER BY a.ASSESSMENT_ID
            """;
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId == null ? -1L : userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("assessmentId", rs.getLong("ASSESSMENT_ID"));
                    m.put("title", rs.getString("TITLE"));
                    long rid = rs.getLong("ROLE_ID");
                    m.put("roleId", rs.wasNull() ? null : rid);
                    m.put("roleName", rs.getString("ROLE_NAME"));
                    long sid = rs.getLong("SKILL_ID");
                    m.put("skillId", rs.wasNull() ? null : sid);
                    m.put("skillName", rs.getString("SKILL_NAME"));
                    m.put("topic", rs.getString("TOPIC"));
                    m.put("difficulty", rs.getString("DIFFICULTY"));
                    m.put("timeLimitMinutes", rs.getInt("TIME_LIMIT_MINUTES"));
                    m.put("passingPercent", rs.getDouble("PASSING_PERCENT"));
                    m.put("description", rs.getString("DESCRIPTION"));
                    m.put("questionCount", rs.getInt("QUESTION_COUNT"));
                    double best = rs.getDouble("BEST_SCORE");
                    m.put("bestScore", rs.wasNull() ? null : best);
                    list.add(m);
                }
            }
        }
        return list;
    }

    /**
     * Starts a new timed attempt and returns questions + options WITHOUT IS_CORRECT.
     */
    public Map<String, Object> startAttempt(long assessmentId, long userId) throws SQLException {
        String metaSql = "SELECT ASSESSMENT_ID, TITLE, TIME_LIMIT_MINUTES, PASSING_PERCENT FROM NH_ASSESSMENTS WHERE ASSESSMENT_ID = ? AND IS_ACTIVE = 1";
        String countSql = "SELECT COUNT(*) FROM NH_MCQ_QUESTIONS WHERE ASSESSMENT_ID = ?";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String title;
                int minutes;
                double passing;
                try (PreparedStatement ps = conn.prepareStatement(metaSql)) {
                    ps.setLong(1, assessmentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("ASSESSMENT_NOT_FOUND");
                        title = rs.getString("TITLE");
                        minutes = rs.getInt("TIME_LIMIT_MINUTES");
                        passing = rs.getDouble("PASSING_PERCENT");
                    }
                }
                int qCount;
                try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                    ps.setLong(1, assessmentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        qCount = rs.next() ? rs.getInt(1) : 0;
                    }
                }
                long attemptId;
                try (PreparedStatement ps = conn.prepareStatement("SELECT SEQ_NH_ASSESSMENT_ATTEMPTS.NEXTVAL FROM DUAL");
                     ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    attemptId = rs.getLong(1);
                }
                Instant expiresAt = Instant.now().plus(minutes, ChronoUnit.MINUTES);
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_ASSESSMENT_ATTEMPTS (ATTEMPT_ID, ASSESSMENT_ID, USER_ID, STATUS, EXPIRES_AT, TOTAL_QUESTIONS) VALUES (?, ?, ?, 'IN_PROGRESS', ?, ?)")) {
                    ps.setLong(1, attemptId);
                    ps.setLong(2, assessmentId);
                    ps.setLong(3, userId);
                    ps.setTimestamp(4, Timestamp.from(expiresAt));
                    ps.setInt(5, qCount);
                    ps.executeUpdate();
                }

                List<Map<String, Object>> questions = loadQuestionsWithoutAnswers(conn, assessmentId);
                conn.commit();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("attemptId", attemptId);
                result.put("assessmentId", assessmentId);
                result.put("title", title);
                result.put("timeLimitMinutes", minutes);
                result.put("passingPercent", passing);
                result.put("expiresAt", expiresAt.toString());
                result.put("questions", questions);
                return result;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private List<Map<String, Object>> loadQuestionsWithoutAnswers(Connection conn, long assessmentId) throws SQLException {
        String qSql = """
            SELECT q.QUESTION_ID, q.SKILL_ID, s.NAME AS SKILL_NAME, q.TOPIC, q.DIFFICULTY, q.QUESTION_TEXT, q.MARKS
              FROM NH_MCQ_QUESTIONS q
              JOIN NH_SKILLS s ON s.SKILL_ID = q.SKILL_ID
             WHERE q.ASSESSMENT_ID = ?
             ORDER BY q.DISPLAY_ORDER, q.QUESTION_ID
            """;
        // Notice: IS_CORRECT is strictly omitted from this SQL query!
        String oSql = "SELECT OPTION_ID, OPTION_LABEL, OPTION_TEXT FROM NH_MCQ_OPTIONS WHERE QUESTION_ID = ? ORDER BY OPTION_LABEL";

        List<Map<String, Object>> questions = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(qSql)) {
            ps.setLong(1, assessmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long qId = rs.getLong("QUESTION_ID");
                    Map<String, Object> q = new LinkedHashMap<>();
                    q.put("questionId", qId);
                    q.put("skillId", rs.getLong("SKILL_ID"));
                    q.put("skillName", rs.getString("SKILL_NAME"));
                    q.put("topic", rs.getString("TOPIC"));
                    q.put("difficulty", rs.getString("DIFFICULTY"));
                    q.put("questionText", rs.getString("QUESTION_TEXT"));
                    q.put("marks", rs.getInt("MARKS"));
                    List<Map<String, Object>> opts = new ArrayList<>();
                    try (PreparedStatement ops = conn.prepareStatement(oSql)) {
                        ops.setLong(1, qId);
                        try (ResultSet ors = ops.executeQuery()) {
                            while (ors.next()) {
                                Map<String, Object> o = new LinkedHashMap<>();
                                o.put("optionId", ors.getLong("OPTION_ID"));
                                o.put("optionLabel", ors.getString("OPTION_LABEL"));
                                o.put("optionText", ors.getString("OPTION_TEXT"));
                                opts.add(o);
                            }
                        }
                    }
                    q.put("options", opts);
                    questions.add(q);
                }
            }
        }
        return questions;
    }

    /**
     * Transactional grading with strict ownership & duplicate-submission guard.
     * Updates NH_USER_ASSESSED_SKILLS for every skill tested inside the attempt.
     */
    public Map<String, Object> submitAttempt(long attemptId, long userId, Map<Long, Long> answers) throws SQLException {
        String lockSql = "SELECT ASSESSMENT_ID, USER_ID, STATUS FROM NH_ASSESSMENT_ATTEMPTS WHERE ATTEMPT_ID = ? FOR UPDATE";
        String qSql = "SELECT QUESTION_ID, SKILL_ID, QUESTION_TEXT, EXPLANATION FROM NH_MCQ_QUESTIONS WHERE ASSESSMENT_ID = ? ORDER BY DISPLAY_ORDER, QUESTION_ID";
        String optCheckSql = "SELECT OPTION_ID, OPTION_LABEL, OPTION_TEXT, IS_CORRECT FROM NH_MCQ_OPTIONS WHERE QUESTION_ID = ?";

        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long assessmentId;
                try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
                    ps.setLong(1, attemptId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new IllegalStateException("ATTEMPT_NOT_FOUND");
                        if (rs.getLong("USER_ID") != userId) throw new IllegalStateException("FORBIDDEN");
                        if (!"IN_PROGRESS".equals(rs.getString("STATUS"))) throw new IllegalStateException("ALREADY_SUBMITTED");
                        assessmentId = rs.getLong("ASSESSMENT_ID");
                    }
                }

                int totalQ = 0;
                int correctCount = 0;
                Map<Long, int[]> skillScores = new HashMap<>();
                List<Map<String, Object>> review = new ArrayList<>();

                try (PreparedStatement ps = conn.prepareStatement(qSql)) {
                    ps.setLong(1, assessmentId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            totalQ++;
                            long qId = rs.getLong("QUESTION_ID");
                            long skillId = rs.getLong("SKILL_ID");
                            Long chosen = answers.get(qId);

                            long correctOptId = -1;
                            String correctLabel = "";
                            String correctText = "";
                            boolean validOption = false;
                            boolean isCorrect = false;

                            try (PreparedStatement ops = conn.prepareStatement(optCheckSql)) {
                                ops.setLong(1, qId);
                                try (ResultSet ors = ops.executeQuery()) {
                                    while (ors.next()) {
                                        long oid = ors.getLong("OPTION_ID");
                                        boolean flag = ors.getInt("IS_CORRECT") == 1;
                                        if (flag) {
                                            correctOptId = oid;
                                            correctLabel = ors.getString("OPTION_LABEL");
                                            correctText = ors.getString("OPTION_TEXT");
                                        }
                                        if (chosen != null && chosen == oid) {
                                            validOption = true;
                                            if (flag) isCorrect = true;
                                        }
                                    }
                                }
                            }

                            if (isCorrect) correctCount++;
                            int[] bucket = skillScores.computeIfAbsent(skillId, k -> new int[]{0, 0});
                            bucket[0]++;
                            if (isCorrect) bucket[1]++;

                            try (PreparedStatement ins = conn.prepareStatement(
                                "INSERT INTO NH_ASSESSMENT_ANSWERS (ANSWER_ID, ATTEMPT_ID, QUESTION_ID, SELECTED_OPTION_ID, IS_CORRECT) VALUES (SEQ_NH_ASSESSMENT_ANSWERS.NEXTVAL, ?, ?, ?, ?)")) {
                                ins.setLong(1, attemptId);
                                ins.setLong(2, qId);
                                if (validOption && chosen != null) ins.setLong(3, chosen); else ins.setNull(3, Types.BIGINT);
                                ins.setInt(4, isCorrect ? 1 : 0);
                                ins.executeUpdate();
                            }

                            Map<String, Object> item = new LinkedHashMap<>();
                            item.put("questionId", qId);
                            item.put("questionText", rs.getString("QUESTION_TEXT"));
                            item.put("selectedOptionId", validOption ? chosen : null);
                            item.put("correctOptionId", correctOptId);
                            item.put("correctOptionLabel", correctLabel);
                            item.put("correctOptionText", correctText);
                            item.put("correct", isCorrect);
                            item.put("explanation", rs.getString("EXPLANATION"));
                            review.add(item);
                        }
                    }
                }

                double scorePercent = totalQ == 0 ? 0.0 : SkillMathUtil.round2(((double) correctCount / totalQ) * 100.0);
                try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE NH_ASSESSMENT_ATTEMPTS SET STATUS = 'SUBMITTED', SUBMITTED_AT = SYSTIMESTAMP, TOTAL_QUESTIONS = ?, CORRECT_COUNT = ?, SCORE_PERCENT = ? WHERE ATTEMPT_ID = ?")) {
                    upd.setInt(1, totalQ);
                    upd.setInt(2, correctCount);
                    upd.setDouble(3, scorePercent);
                    upd.setLong(4, attemptId);
                    upd.executeUpdate();
                }

                // Persist skill-level assessed proficiency (derived strictly from server grading)
                String mergeSql = """
                    MERGE INTO NH_USER_ASSESSED_SKILLS dst
                    USING (SELECT ? AS USER_ID, ? AS SKILL_ID FROM DUAL) src
                       ON (dst.USER_ID = src.USER_ID AND dst.SKILL_ID = src.SKILL_ID)
                    WHEN MATCHED THEN
                      UPDATE SET dst.PROFICIENCY_LEVEL = ?, dst.LAST_SCORE_PERCENT = ?, dst.ATTEMPT_ID = ?, dst.ASSESSED_AT = SYSTIMESTAMP
                    WHEN NOT MATCHED THEN
                      INSERT (ASSESSED_ID, USER_ID, SKILL_ID, PROFICIENCY_LEVEL, LAST_SCORE_PERCENT, ATTEMPT_ID)
                      VALUES (SEQ_NH_USER_ASSESSED_SKILLS.NEXTVAL, ?, ?, ?, ?, ?)
                    """;
                for (Map.Entry<Long, int[]> e : skillScores.entrySet()) {
                    double pct = e.getValue()[0] == 0 ? 0.0 : ((double) e.getValue()[1] / e.getValue()[0]) * 100.0;
                    int level = SkillMathUtil.scoreToProficiencyLevel(pct);
                    try (PreparedStatement ps = conn.prepareStatement(mergeSql)) {
                        ps.setLong(1, userId);
                        ps.setLong(2, e.getKey());
                        ps.setInt(3, level);
                        ps.setDouble(4, SkillMathUtil.round2(pct));
                        ps.setLong(5, attemptId);
                        ps.setLong(6, userId);
                        ps.setLong(7, e.getKey());
                        ps.setInt(8, level);
                        ps.setDouble(9, SkillMathUtil.round2(pct));
                        ps.setLong(10, attemptId);
                        ps.executeUpdate();
                    }
                }

                conn.commit();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("attemptId", attemptId);
                result.put("totalQuestions", totalQ);
                result.put("correctCount", correctCount);
                result.put("scorePercent", scorePercent);
                result.put("review", review);
                return result;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public List<Map<String, Object>> listHistory(long userId) throws SQLException {
        String sql = """
            SELECT att.ATTEMPT_ID, att.ASSESSMENT_ID, a.TITLE, att.STATUS,
                   att.TOTAL_QUESTIONS, att.CORRECT_COUNT, att.SCORE_PERCENT,
                   att.STARTED_AT, att.SUBMITTED_AT
              FROM NH_ASSESSMENT_ATTEMPTS att
              JOIN NH_ASSESSMENTS a ON a.ASSESSMENT_ID = att.ASSESSMENT_ID
             WHERE att.USER_ID = ?
             ORDER BY att.STARTED_AT DESC
            """;
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("attemptId", rs.getLong("ATTEMPT_ID"));
                    m.put("assessmentId", rs.getLong("ASSESSMENT_ID"));
                    m.put("title", rs.getString("TITLE"));
                    m.put("status", rs.getString("STATUS"));
                    m.put("totalQuestions", rs.getInt("TOTAL_QUESTIONS"));
                    m.put("correctCount", rs.getInt("CORRECT_COUNT"));
                    m.put("scorePercent", rs.getDouble("SCORE_PERCENT"));
                    Timestamp st = rs.getTimestamp("STARTED_AT");
                    Timestamp sb = rs.getTimestamp("SUBMITTED_AT");
                    m.put("startedAt", st == null ? null : st.toInstant().toString());
                    m.put("submittedAt", sb == null ? null : sb.toInstant().toString());
                    list.add(m);
                }
            }
        }
        return list;
    }

    public List<Map<String, Object>> listInterviewQuestions(Long roleId, Long skillId, String difficulty, String search) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            SELECT q.INTERVIEW_Q_ID, q.ROLE_ID, r.NAME AS ROLE_NAME, q.SKILL_ID, s.NAME AS SKILL_NAME,
                   q.TOPIC, q.DIFFICULTY, q.QUESTION_TEXT, q.ANSWER_GUIDE
              FROM NH_INTERVIEW_QUESTIONS q
              LEFT JOIN NH_JOB_ROLES r ON r.ROLE_ID = q.ROLE_ID
              JOIN NH_SKILLS s ON s.SKILL_ID = q.SKILL_ID
             WHERE 1=1
            """);
        List<Object> params = new ArrayList<>();
        if (roleId != null) { sql.append(" AND q.ROLE_ID = ?"); params.add(roleId); }
        if (skillId != null) { sql.append(" AND q.SKILL_ID = ?"); params.add(skillId); }
        if (difficulty != null && !difficulty.isBlank()) { sql.append(" AND UPPER(q.DIFFICULTY) = UPPER(?)"); params.add(difficulty.trim()); }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(q.QUESTION_TEXT) LIKE ? OR LOWER(q.TOPIC) LIKE ?)");
            String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            params.add(like); params.add(like);
        }
        sql.append(" ORDER BY q.ROLE_ID, q.INTERVIEW_Q_ID");
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection conn = DatabaseConnectionPool.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("interviewQId", rs.getLong("INTERVIEW_Q_ID"));
                    long rid = rs.getLong("ROLE_ID");
                    m.put("roleId", rs.wasNull() ? null : rid);
                    m.put("roleName", rs.getString("ROLE_NAME"));
                    m.put("skillId", rs.getLong("SKILL_ID"));
                    m.put("skillName", rs.getString("SKILL_NAME"));
                    m.put("topic", rs.getString("TOPIC"));
                    m.put("difficulty", rs.getString("DIFFICULTY"));
                    m.put("questionText", rs.getString("QUESTION_TEXT"));
                    m.put("answerGuide", rs.getString("ANSWER_GUIDE"));
                    list.add(m);
                }
            }
        }
        return list;
    }

    public long createMcqQuestion(long assessmentId, long skillId, String topic, String difficulty, String questionText, String explanation, List<Map<String, Object>> options) throws SQLException {
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long qId;
                try (PreparedStatement ps = conn.prepareStatement("SELECT SEQ_NH_MCQ_QUESTIONS.NEXTVAL FROM DUAL");
                     ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    qId = rs.getLong(1);
                }
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO NH_MCQ_QUESTIONS (QUESTION_ID, ASSESSMENT_ID, SKILL_ID, TOPIC, DIFFICULTY, QUESTION_TEXT, EXPLANATION, MARKS) VALUES (?, ?, ?, ?, ?, ?, ?, 1)")) {
                    ps.setLong(1, qId);
                    ps.setLong(2, assessmentId);
                    ps.setLong(3, skillId);
                    ps.setString(4, topic);
                    ps.setString(5, difficulty);
                    ps.setString(6, questionText);
                    ps.setString(7, explanation);
                    ps.executeUpdate();
                }
                for (Map<String, Object> opt : options) {
                    try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO NH_MCQ_OPTIONS (OPTION_ID, QUESTION_ID, OPTION_LABEL, OPTION_TEXT, IS_CORRECT) VALUES (SEQ_NH_MCQ_OPTIONS.NEXTVAL, ?, ?, ?, ?)")) {
                        ps.setLong(1, qId);
                        ps.setString(2, String.valueOf(opt.get("label")));
                        ps.setString(3, String.valueOf(opt.get("text")));
                        ps.setInt(4, Boolean.TRUE.equals(opt.get("correct")) ? 1 : 0);
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return qId;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public long createInterviewQuestion(Long roleId, long skillId, String topic, String difficulty, String text, String guide) throws SQLException {
        String sql = "INSERT INTO NH_INTERVIEW_QUESTIONS (INTERVIEW_Q_ID, ROLE_ID, SKILL_ID, TOPIC, DIFFICULTY, QUESTION_TEXT, ANSWER_GUIDE) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnectionPool.getConnection()) {
            long id;
            try (PreparedStatement ps = conn.prepareStatement("SELECT SEQ_NH_INTERVIEW_QUESTIONS.NEXTVAL FROM DUAL");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                id = rs.getLong(1);
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                if (roleId == null) ps.setNull(2, Types.BIGINT); else ps.setLong(2, roleId);
                ps.setLong(3, skillId);
                ps.setString(4, topic);
                ps.setString(5, difficulty);
                ps.setString(6, text);
                ps.setString(7, guide);
                ps.executeUpdate();
            }
            return id;
        }
    }
}
