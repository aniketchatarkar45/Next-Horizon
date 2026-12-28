package com.nexthorizon.servlet;

import com.nexthorizon.dao.*;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.GraphCycleUtil;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Module 18 Admin Panel REST API (protected by AdminFilter: ROLE == 'ADMIN').
 */
@WebServlet(urlPatterns = {"/api/admin/*"})
public class AdminServlet extends BaseServlet {
    private static final Set<String> LEVELS = Set.of("ENTRY", "JUNIOR", "MID", "SENIOR");
    private static final Set<String> DIFFS = Set.of("BEGINNER", "INTERMEDIATE", "ADVANCED");
    private static final Set<String> IMPORTANCES = Set.of("CRITICAL", "CORE", "OPTIONAL");
    private static final Set<String> DECISIONS = Set.of("APPROVED", "REJECTED");

    private final UserDao userDao = new UserDao();
    private final RoleSkillDao roleSkillDao = new RoleSkillDao();
    private final AssessmentDao assessmentDao = new AssessmentDao();
    private final LearningDao learningDao = new LearningDao();
    private final EvidenceDao evidenceDao = new EvidenceDao();
    private final AnalyticsDao analyticsDao = new AnalyticsDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (path) {
                case "/stats" -> JsonUtil.writeSuccess(resp, 200, "Admin statistics loaded.", analyticsDao.getAdminStats());
                case "/users" -> {
                    int page = ValidationUtil.clampPage(req.getParameter("page"));
                    int size = ValidationUtil.clampPageSize(req.getParameter("pageSize"), 15, 50);
                    JsonUtil.writeSuccess(resp, 200, "Users retrieved.", userDao.listUsersAdmin(req.getParameter("search"), page, size));
                }
                case "/roles" -> JsonUtil.writeSuccess(resp, 200, "All job roles retrieved.",
                    roleSkillDao.listRoles(req.getParameter("search"), req.getParameter("category"), req.getParameter("level"), true));
                case "/evidence" -> JsonUtil.writeSuccess(resp, 200, "Evidence review queue loaded.",
                    evidenceDao.listAllEvidenceAdmin(req.getParameter("status")));
                case "/audit-logs" -> JsonUtil.writeSuccess(resp, 200, "Audit logs loaded.", analyticsDao.listAuditLogs(100));
                default -> throw AppException.notFound("Unknown admin GET endpoint.");
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long adminId = requireUserId(req);
            switch (path) {
                case "/categories" -> {
                    CatReq b = JsonUtil.readBody(req, CatReq.class);
                    if (ValidationUtil.isBlank(b.name())) throw AppException.badRequest("Category name is required.");
                    long id = roleSkillDao.createCategory(b.name().trim(), ValidationUtil.trim(b.description()), b.displayOrder() == null ? 0 : b.displayOrder());
                    analyticsDao.writeAuditLog(adminId, "CREATE_CATEGORY", "NH_SKILL_CATEGORIES", id, "Created category " + b.name());
                    JsonUtil.writeSuccess(resp, 201, "Skill category created.", Map.of("categoryId", id));
                }
                case "/skills" -> {
                    SkillReq b = JsonUtil.readBody(req, SkillReq.class);
                    if (b.categoryId() == null || ValidationUtil.isBlank(b.name())) throw AppException.badRequest("Category and skill name are required.");
                    long id = roleSkillDao.createSkill(b.categoryId(), b.name().trim(), ValidationUtil.trim(b.description()), 5);
                    analyticsDao.writeAuditLog(adminId, "CREATE_SKILL", "NH_SKILLS", id, "Created skill " + b.name());
                    JsonUtil.writeSuccess(resp, 201, "Skill created.", Map.of("skillId", id));
                }
                case "/dependencies" -> {
                    DepReq b = JsonUtil.readBody(req, DepReq.class);
                    if (b.skillId() == null || b.prerequisiteId() == null) throw AppException.badRequest("skillId and prerequisiteId are required.");
                    if (b.skillId().equals(b.prerequisiteId())) throw AppException.conflict("A skill cannot depend on itself.");
                    List<GraphCycleUtil.Edge> edges = roleSkillDao.listDependencyEdges();
                    if (GraphCycleUtil.isDuplicate(edges, b.skillId(), b.prerequisiteId())) {
                        throw AppException.conflict("That dependency relationship already exists.");
                    }
                    if (GraphCycleUtil.wouldCreateCycle(edges, b.skillId(), b.prerequisiteId())) {
                        throw AppException.conflict("Adding this prerequisite would create a circular dependency.");
                    }
                    String strength = "RECOMMENDED".equalsIgnoreCase(b.strength()) ? "RECOMMENDED" : "REQUIRED";
                    long id = roleSkillDao.createDependency(b.skillId(), b.prerequisiteId(), strength, ValidationUtil.trim(b.rationale()));
                    analyticsDao.writeAuditLog(adminId, "CREATE_DEPENDENCY", "NH_SKILL_DEPENDENCIES", id, "Added prerequisite edge");
                    JsonUtil.writeSuccess(resp, 201, "Skill dependency added.", Map.of("dependencyId", id));
                }
                case "/roles" -> {
                    RoleReq b = JsonUtil.readBody(req, RoleReq.class);
                    if (ValidationUtil.isBlank(b.name()) || ValidationUtil.isBlank(b.category()) || !ValidationUtil.isValidEnum(b.experienceLevel(), LEVELS)) {
                        throw AppException.badRequest("Valid role name, category, and experience level are required.");
                    }
                    long id = roleSkillDao.createRoleWithV1(b.name().trim(), b.category().trim(), b.experienceLevel().toUpperCase(), ValidationUtil.trim(b.description()), adminId);
                    analyticsDao.writeAuditLog(adminId, "CREATE_ROLE", "NH_JOB_ROLES", id, "Created role " + b.name());
                    JsonUtil.writeSuccess(resp, 201, "Job role created with version 1.", Map.of("roleId", id));
                }
                case "/mappings" -> {
                    MappingReq b = JsonUtil.readBody(req, MappingReq.class);
                    if (b.roleId() == null || b.roleVersion() == null || b.skillId() == null || b.requiredLevel() == null || b.requiredLevel() < 0 || b.requiredLevel() > 5 || b.weight() == null || b.weight() < 0) {
                        throw AppException.badRequest("Invalid role-skill mapping parameters.");
                    }
                    String imp = ValidationUtil.isValidEnum(b.importance(), IMPORTANCES) ? b.importance().toUpperCase() : "CORE";
                    roleSkillDao.upsertRoleSkillMapping(b.roleId(), b.roleVersion(), b.skillId(), b.requiredLevel(), b.weight(), imp);
                    analyticsDao.writeAuditLog(adminId, "UPSERT_MAPPING", "NH_ROLE_SKILL_MAPPINGS", b.roleId(), "Updated role v" + b.roleVersion() + " mapping");
                    JsonUtil.writeSuccess(resp, 200, "Role-skill mapping saved.", null);
                }
                case "/resources" -> {
                    ResourceReq b = JsonUtil.readBody(req, ResourceReq.class);
                    if (b.skillId() == null || ValidationUtil.isBlank(b.title()) || !ValidationUtil.isValidHttpUrl(b.resourceUrl()) || !ValidationUtil.isValidEnum(b.difficulty(), DIFFS)) {
                        throw AppException.badRequest("Valid skill, title, http/https URL, and difficulty are required.");
                    }
                    long id = learningDao.createResource(b.skillId(), ValidationUtil.isBlank(b.category()) ? "Documentation" : b.category().trim(),
                        b.title().trim(), ValidationUtil.isBlank(b.provider()) ? "Community" : b.provider().trim(),
                        b.resourceUrl().trim(), b.difficulty().toUpperCase(), b.estimatedHours() == null ? 2.0 : Math.max(0.5, b.estimatedHours()), ValidationUtil.trim(b.description()));
                    analyticsDao.writeAuditLog(adminId, "CREATE_RESOURCE", "NH_LEARNING_RESOURCES", id, "Added resource " + b.title());
                    JsonUtil.writeSuccess(resp, 201, "Learning resource created.", Map.of("resourceId", id));
                }
                case "/mcqs" -> {
                    McqReq b = JsonUtil.readBody(req, McqReq.class);
                    if (b.assessmentId() == null || b.skillId() == null || ValidationUtil.isBlank(b.questionText()) || b.options() == null || b.options().size() < 2) {
                        throw AppException.badRequest("Assessment, skill, question text, and at least 2 options are required.");
                    }
                    long id = assessmentDao.createMcqQuestion(b.assessmentId(), b.skillId(),
                        ValidationUtil.isBlank(b.topic()) ? "General" : b.topic().trim(),
                        ValidationUtil.isValidEnum(b.difficulty(), DIFFS) ? b.difficulty().toUpperCase() : "INTERMEDIATE",
                        b.questionText().trim(), ValidationUtil.trim(b.explanation()), b.options());
                    analyticsDao.writeAuditLog(adminId, "CREATE_MCQ", "NH_MCQ_QUESTIONS", id, "Created MCQ question");
                    JsonUtil.writeSuccess(resp, 201, "MCQ question added.", Map.of("questionId", id));
                }
                case "/interviews" -> {
                    InterviewReq b = JsonUtil.readBody(req, InterviewReq.class);
                    if (b.skillId() == null || ValidationUtil.isBlank(b.questionText())) throw AppException.badRequest("Skill and question text are required.");
                    long id = assessmentDao.createInterviewQuestion(b.roleId(), b.skillId(),
                        ValidationUtil.isBlank(b.topic()) ? "General" : b.topic().trim(),
                        ValidationUtil.isValidEnum(b.difficulty(), DIFFS) ? b.difficulty().toUpperCase() : "INTERMEDIATE",
                        b.questionText().trim(), ValidationUtil.trim(b.answerGuide()));
                    analyticsDao.writeAuditLog(adminId, "CREATE_INTERVIEW_Q", "NH_INTERVIEW_QUESTIONS", id, "Added interview question");
                    JsonUtil.writeSuccess(resp, 201, "Interview question added.", Map.of("interviewQId", id));
                }
                default -> {
                    if (path.matches("^/roles/\\d+/versions$")) {
                        long roleId = Long.parseLong(path.split("/")[2]);
                        VersionReq b = JsonUtil.readBody(req, VersionReq.class);
                        if (ValidationUtil.isBlank(b.changeSummary())) throw AppException.badRequest("Change summary is required.");
                        int ver = roleSkillDao.createNewRoleVersion(roleId, b.changeSummary().trim(), adminId);
                        analyticsDao.writeAuditLog(adminId, "CREATE_ROLE_VERSION", "NH_JOB_ROLE_VERSIONS", roleId, "Created version v" + ver);
                        JsonUtil.writeSuccess(resp, 201, "New immutable role version created.", Map.of("versionNumber", ver));
                        return;
                    }
                    throw AppException.notFound("Unknown admin POST endpoint.");
                }
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long adminId = requireUserId(req);
            if (path.matches("^/evidence/\\d+/review$")) {
                long evidenceId = Long.parseLong(path.split("/")[2]);
                ReviewReq b = JsonUtil.readBody(req, ReviewReq.class);
                if (!ValidationUtil.isValidEnum(b.decision(), DECISIONS)) throw AppException.badRequest("Decision must be APPROVED or REJECTED.");
                boolean ok = evidenceDao.reviewEvidence(adminId, evidenceId, b.decision().toUpperCase(), ValidationUtil.trim(b.notes()));
                if (!ok) throw AppException.notFound("Evidence record not found.");
                analyticsDao.writeAuditLog(adminId, "REVIEW_EVIDENCE", "NH_SKILL_EVIDENCE", evidenceId, "Marked evidence " + b.decision().toUpperCase());
                JsonUtil.writeSuccess(resp, 200, "Evidence review recorded.", null);
                return;
            }
            if (path.matches("^/users/\\d+/status$")) {
                long targetUserId = Long.parseLong(path.split("/")[2]);
                if (targetUserId == adminId) throw AppException.conflict("You cannot deactivate your own admin account.");
                StatusReq b = JsonUtil.readBody(req, StatusReq.class);
                boolean ok = userDao.setUserActive(targetUserId, Boolean.TRUE.equals(b.active()));
                if (!ok) throw AppException.notFound("User not found.");
                analyticsDao.writeAuditLog(adminId, "USER_STATUS", "NH_USERS", targetUserId, "Set active=" + b.active());
                JsonUtil.writeSuccess(resp, 200, "User status updated.", null);
                return;
            }
            throw AppException.notFound("Unknown admin PUT endpoint.");
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            long adminId = requireUserId(req);
            if (path.matches("^/skills/\\d+$")) {
                long id = Long.parseLong(path.split("/")[2]);
                if (!roleSkillDao.deleteSkill(id)) throw AppException.notFound("Skill not found.");
                analyticsDao.writeAuditLog(adminId, "DELETE_SKILL", "NH_SKILLS", id, "Deleted skill " + id);
                resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return;
            }
            if (path.matches("^/dependencies/\\d+$")) {
                long id = Long.parseLong(path.split("/")[2]);
                if (!roleSkillDao.deleteDependency(id)) throw AppException.notFound("Dependency not found.");
                analyticsDao.writeAuditLog(adminId, "DELETE_DEPENDENCY", "NH_SKILL_DEPENDENCIES", id, "Deleted dependency " + id);
                resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return;
            }
            if (path.matches("^/resources/\\d+$")) {
                long id = Long.parseLong(path.split("/")[2]);
                if (!learningDao.deleteResource(id)) throw AppException.notFound("Resource not found.");
                analyticsDao.writeAuditLog(adminId, "DELETE_RESOURCE", "NH_LEARNING_RESOURCES", id, "Deleted resource " + id);
                resp.setStatus(HttpServletResponse.SC_NO_CONTENT);
                return;
            }
            throw AppException.notFound("Unknown admin DELETE endpoint.");
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record CatReq(String name, String description, Integer displayOrder) {}
    private record SkillReq(Long categoryId, String name, String description) {}
    private record DepReq(Long skillId, Long prerequisiteId, String strength, String rationale) {}
    private record RoleReq(String name, String category, String experienceLevel, String description) {}
    private record VersionReq(String changeSummary) {}
    private record MappingReq(Long roleId, Integer roleVersion, Long skillId, Integer requiredLevel, Double weight, String importance) {}
    private record ResourceReq(Long skillId, String category, String title, String provider, String resourceUrl, String difficulty, Double estimatedHours, String description) {}
    private record McqReq(Long assessmentId, Long skillId, String topic, String difficulty, String questionText, String explanation, List<Map<String, Object>> options) {}
    private record InterviewReq(Long roleId, Long skillId, String topic, String difficulty, String questionText, String answerGuide) {}
    private record ReviewReq(String decision, String notes) {}
    private record StatusReq(Boolean active) {}
}
