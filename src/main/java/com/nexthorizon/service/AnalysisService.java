package com.nexthorizon.service;

import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.dao.EvidenceDao;
import com.nexthorizon.dao.RoleSkillDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.GraphCycleUtil;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.SkillMathUtil;

import java.sql.SQLException;
import java.util.*;

/**
 * Orchestrates Modules 6 (Gap), 7 (Priority), 11 (Reality Check), 13 (Readiness), and 17 (Progress).
 */
public class AnalysisService {
    private final RoleSkillDao roleSkillDao = new RoleSkillDao();
    private final EvidenceDao evidenceDao = new EvidenceDao();
    private final AnalyticsDao analyticsDao = new AnalyticsDao();

    public Map<String, Object> analyzeRoleForUser(long userId, long roleId, Integer versionOverride, String basis) throws SQLException {
        Optional<Map<String, Object>> roleOpt = roleSkillDao.getRoleDetail(roleId, versionOverride);
        if (roleOpt.isEmpty()) {
            throw AppException.notFound("Job role not found.");
        }
        Map<String, Object> role = roleOpt.get();
        int selectedVersion = (Integer) role.get("selectedVersion");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> mappings = (List<Map<String, Object>>) role.get("skills");

        Map<Long, Integer> assessed = evidenceDao.getAssessedSkills(userId);
        Set<Long> verifiedIds = evidenceDao.getVerifiedSkillIds(userId);
        List<GraphCycleUtil.Edge> edges = roleSkillDao.listDependencyEdges();

        Map<Long, Integer> unlockCounts = new HashMap<>();
        for (GraphCycleUtil.Edge e : edges) {
            unlockCounts.merge(e.prerequisiteId(), 1, Integer::sum);
        }

        List<SkillMathUtil.RoleRequirement> reqs = new ArrayList<>();
        for (Map<String, Object> m : mappings) {
            long skillId = (Long) m.get("skillId");
            reqs.add(new SkillMathUtil.RoleRequirement(
                skillId,
                (String) m.get("skillName"),
                (String) m.get("categoryName"),
                (Integer) m.get("requiredLevel"),
                (Double) m.get("weight"),
                (String) m.get("importance"),
                assessed.get(skillId),
                verifiedIds.contains(skillId),
                unlockCounts.getOrDefault(skillId, 0)
            ));
        }

        String normalizedBasis = "VERIFIED".equalsIgnoreCase(basis) ? "VERIFIED" : "ASSESSED";
        SkillMathUtil.AnalysisSummary summary = SkillMathUtil.evaluate(reqs, normalizedBasis);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("roleId", roleId);
        out.put("roleName", role.get("name"));
        out.put("roleVersion", selectedVersion);
        out.put("basis", normalizedBasis);
        out.put("noActiveRequirements", summary.noActiveRequirements());
        out.put("message", summary.noActiveRequirements() ? "No Active Requirements" : "Analysis complete");
        out.put("totalWeight", summary.totalWeight());
        out.put("readinessPercent", summary.readinessPercent());
        out.put("coveragePercent", summary.coveragePercent());
        out.put("strongCount", summary.strongCount());
        out.put("weakCount", summary.weakCount());
        out.put("missingCount", summary.missingCount());
        out.put("completedCount", summary.completedCount());
        out.put("items", summary.items());
        return out;
    }

    public Map<String, Object> saveReadinessSnapshot(long userId, long roleId, String basis) throws SQLException {
        Map<String, Object> analysis = analyzeRoleForUser(userId, roleId, null, basis);
        long id = analyticsDao.saveSnapshot(
            userId,
            roleId,
            (Integer) analysis.get("roleVersion"),
            (Double) analysis.get("readinessPercent"),
            (Double) analysis.get("coveragePercent"),
            (Integer) analysis.get("strongCount"),
            (Integer) analysis.get("weakCount"),
            (Integer) analysis.get("missingCount"),
            (Double) analysis.get("totalWeight"),
            (String) analysis.get("basis"),
            JsonUtil.gson().toJson(analysis.get("items"))
        );
        Map<String, Object> out = new LinkedHashMap<>(analysis);
        out.put("snapshotId", id);
        return out;
    }

    /** Module 11: Compare Self-Claimed, Assessed, and Verified skills clearly. */
    public List<Map<String, Object>> buildRealityCheck(long userId, Long roleId) throws SQLException {
        Map<Long, Integer> claimed = evidenceDao.getClaimedSkills(userId);
        Map<Long, Integer> assessed = evidenceDao.getAssessedSkills(userId);
        Set<Long> verified = evidenceDao.getVerifiedSkillIds(userId);
        List<Map<String, Object>> skills = roleSkillDao.listSkills(null, null);

        Set<Long> roleFilter = null;
        if (roleId != null) {
            Optional<Map<String, Object>> r = roleSkillDao.getRoleDetail(roleId, null);
            if (r.isPresent()) {
                roleFilter = new HashSet<>();
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> maps = (List<Map<String, Object>>) r.get().get("skills");
                for (Map<String, Object> m : maps) roleFilter.add((Long) m.get("skillId"));
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> s : skills) {
            long skillId = (Long) s.get("skillId");
            if (roleFilter != null && !roleFilter.contains(skillId)) continue;
            Integer c = claimed.get(skillId);
            Integer a = assessed.get(skillId);
            boolean v = verified.contains(skillId);

            String alignment;
            if (c != null && a != null && c > a + 1) alignment = "OVERESTIMATED";
            else if (c != null && a != null && a > c) alignment = "UNDERESTIMATED";
            else if (c != null && a == null) alignment = "UNASSESSED_CLAIM";
            else if (v) alignment = "VERIFIED";
            else if (a != null) alignment = "ASSESSED_ONLY";
            else alignment = "NOT_STARTED";

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("skillId", skillId);
            row.put("skillName", s.get("name"));
            row.put("categoryName", s.get("categoryName"));
            row.put("claimedLevel", c);
            row.put("assessedLevel", a);
            row.put("verified", v);
            row.put("alignment", alignment);
            rows.add(row);
        }
        return rows;
    }

    public Map<String, Object> diffRoleVersions(long roleId, int fromVersion, int toVersion) throws SQLException {
        List<Map<String, Object>> oldMaps = roleSkillDao.listRoleSkillMappings(roleId, fromVersion);
        List<Map<String, Object>> newMaps = roleSkillDao.listRoleSkillMappings(roleId, toVersion);

        Map<Long, Map<String, Object>> oldBySkill = new HashMap<>();
        Map<Long, Map<String, Object>> newBySkill = new HashMap<>();
        Set<Long> allSkillIds = new LinkedHashSet<>();

        for (Map<String, Object> m : oldMaps) {
            long sid = (Long) m.get("skillId");
            oldBySkill.put(sid, m);
            allSkillIds.add(sid);
        }
        for (Map<String, Object> m : newMaps) {
            long sid = (Long) m.get("skillId");
            newBySkill.put(sid, m);
            allSkillIds.add(sid);
        }

        List<Map<String, Object>> diffs = new ArrayList<>();
        for (Long sid : allSkillIds) {
            Map<String, Object> o = oldBySkill.get(sid);
            Map<String, Object> n = newBySkill.get(sid);
            String name = (String) (n != null ? n.get("skillName") : o.get("skillName"));
            diffs.add(SkillMathUtil.toDiffRow(
                name,
                o == null ? null : (Integer) o.get("requiredLevel"),
                n == null ? null : (Integer) n.get("requiredLevel"),
                o == null ? null : (Double) o.get("weight"),
                n == null ? null : (Double) n.get("weight")
            ));
        }
        return Map.of("roleId", roleId, "fromVersion", fromVersion, "toVersion", toVersion, "changes", diffs);
    }
}
