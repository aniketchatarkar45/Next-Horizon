package com.nexthorizon.service;

import com.nexthorizon.dao.LearningDao;
import com.nexthorizon.dao.RoleSkillDao;
import com.nexthorizon.util.GraphCycleUtil;
import com.nexthorizon.util.SkillMathUtil;

import java.sql.SQLException;
import java.util.*;

/**
 * Generates personalized, prerequisite-ordered learning roadmaps (Module 8)
 * directly from the user's real gap analysis and Oracle learning resources.
 */
public class RoadmapService {
    private final AnalysisService analysisService = new AnalysisService();
    private final LearningDao learningDao = new LearningDao();
    private final RoleSkillDao roleSkillDao = new RoleSkillDao();

    @SuppressWarnings("unchecked")
    public long generateRoadmapForRole(long userId, long roleId, String customTitle) throws SQLException {
        Map<String, Object> analysis = analysisService.analyzeRoleForUser(userId, roleId, null, "ASSESSED");
        List<SkillMathUtil.GapItem> gaps = ((List<SkillMathUtil.GapItem>) analysis.get("items"))
            .stream().filter(g -> g.gap() > 0).toList();

        Set<Long> gapSkillIds = new LinkedHashSet<>();
        Map<Long, SkillMathUtil.GapItem> gapMap = new HashMap<>();
        for (SkillMathUtil.GapItem g : gaps) {
            gapSkillIds.add(g.skillId());
            gapMap.put(g.skillId(), g);
        }

        // Order tasks respecting prerequisite dependency graph
        List<Long> orderedIds = GraphCycleUtil.topologicalOrder(gapSkillIds, roleSkillDao.listDependencyEdges());
        List<Map<String, Object>> resources = learningDao.listResources(null, null, null, null);
        Map<Long, Map<String, Object>> firstResourceBySkill = new HashMap<>();
        for (Map<String, Object> r : resources) {
            firstResourceBySkill.putIfAbsent((Long) r.get("skillId"), r);
        }

        List<Map<String, Object>> tasks = new ArrayList<>();
        for (Long skillId : orderedIds) {
            SkillMathUtil.GapItem g = gapMap.get(skillId);
            if (g == null) continue;
            Map<String, Object> res = firstResourceBySkill.get(skillId);
            double estHours = res != null ? (Double) res.get("estimatedHours") : (g.gap() * 3.0);
            Map<String, Object> task = new LinkedHashMap<>();
            task.put("skillId", skillId);
            task.put("resourceId", res != null ? (Long) res.get("resourceId") : null);
            task.put("title", "Build " + g.skillName() + " to Level " + g.requiredLevel());
            task.put("description", g.rationale());
            task.put("priority", "HIGH".equals(g.priorityLevel()) ? "HIGH" : ("MEDIUM".equals(g.priorityLevel()) ? "MEDIUM" : "LOW"));
            task.put("estimatedHours", Math.max(1.0, estHours));
            tasks.add(task);
        }

        String roleName = (String) analysis.get("roleName");
        String title = (customTitle == null || customTitle.isBlank()) ? roleName + " Learning Roadmap" : customTitle.trim();
        String objective = tasks.isEmpty()
            ? "All current role requirements are met; maintain skills through assessments and evidence."
            : "Close " + tasks.size() + " identified skill gap(s) in prerequisite order toward " + roleName + " readiness.";

        return learningDao.createRoadmapWithTasks(userId, roleId, (Integer) analysis.get("roleVersion"), title, objective, tasks);
    }
}
