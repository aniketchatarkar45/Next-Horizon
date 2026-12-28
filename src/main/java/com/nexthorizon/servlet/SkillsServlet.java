package com.nexthorizon.servlet;

import com.nexthorizon.dao.EvidenceDao;
import com.nexthorizon.dao.RoleSkillDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.GraphCycleUtil;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.ValidationUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

@WebServlet(urlPatterns = {"/api/skills", "/api/skills/*"})
public class SkillsServlet extends BaseServlet {
    private final RoleSkillDao roleSkillDao = new RoleSkillDao();
    private final EvidenceDao evidenceDao = new EvidenceDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (path) {
                case "", "/" -> {
                    Long catId = ValidationUtil.parseLongId(req.getParameter("categoryId"));
                    JsonUtil.writeSuccess(resp, 200, "Skills retrieved.", roleSkillDao.listSkills(req.getParameter("search"), catId));
                }
                case "/categories" -> JsonUtil.writeSuccess(resp, 200, "Skill categories retrieved.", roleSkillDao.listCategories());
                case "/claimed" -> {
                    long userId = requireUserId(req);
                    JsonUtil.writeSuccess(resp, 200, "Self-claimed skills loaded.", evidenceDao.getClaimedSkills(userId));
                }
                case "/dependencies" -> {
                    List<Map<String, Object>> deps = roleSkillDao.listDependencies();
                    List<Map<String, Object>> skills = roleSkillDao.listSkills(null, null);
                    Set<Long> ids = new LinkedHashSet<>();
                    Map<Long, String> names = new HashMap<>();
                    for (Map<String, Object> s : skills) {
                        long id = (Long) s.get("skillId");
                        ids.add(id);
                        names.put(id, (String) s.get("name"));
                    }
                    List<Long> order = GraphCycleUtil.topologicalOrder(ids, roleSkillDao.listDependencyEdges());
                    List<Map<String, Object>> ordered = new ArrayList<>();
                    for (Long id : order) ordered.add(Map.of("skillId", id, "skillName", names.getOrDefault(id, "")));
                    JsonUtil.writeSuccess(resp, 200, "Skill dependencies loaded.", Map.of("edges", deps, "learningOrder", ordered));
                }
                default -> throw AppException.notFound("Unknown skills endpoint.");
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            if (!"/claimed".equals(path)) throw AppException.notFound("Unknown endpoint.");
            long userId = requireUserId(req);
            ClaimReq body = JsonUtil.readBody(req, ClaimReq.class);
            if (body.skillId() == null || body.proficiencyLevel() == null || body.proficiencyLevel() < 0 || body.proficiencyLevel() > 5) {
                throw AppException.validation("Invalid claimed skill values.",
                    Map.of("proficiencyLevel", "Proficiency must be between 0 and 5."));
            }
            evidenceDao.upsertClaimedSkill(userId, body.skillId(), body.proficiencyLevel(), ValidationUtil.trim(body.notes()));
            JsonUtil.writeSuccess(resp, 200, "Self-claimed skill saved (not yet verified).", evidenceDao.getClaimedSkills(userId));
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private record ClaimReq(Long skillId, Integer proficiencyLevel, String notes) {}
}
