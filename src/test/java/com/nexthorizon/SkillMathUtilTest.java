package com.nexthorizon;

import com.nexthorizon.util.SkillMathUtil;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SkillMathUtilTest {

    @Test
    void gapIsNeverNegative() {
        assertEquals(0, SkillMathUtil.computeGap(3, 5));
        assertEquals(0, SkillMathUtil.computeGap(3, 3));
        assertEquals(2, SkillMathUtil.computeGap(4, 2));
        assertEquals(4, SkillMathUtil.computeGap(4, null));
        assertEquals(0, SkillMathUtil.computeGap(0, 0));
    }

    @Test
    void excludesZeroRequirementAndHandlesNoActiveWeight() {
        List<SkillMathUtil.RoleRequirement> zeroReqs = List.of(
            new SkillMathUtil.RoleRequirement(1, "Legacy", "Other", 0, 2.0, "OPTIONAL", null, false, 0)
        );
        SkillMathUtil.AnalysisSummary summary = SkillMathUtil.evaluate(zeroReqs, "ASSESSED");
        assertTrue(summary.noActiveRequirements());
        assertEquals(0.0, summary.readinessPercent());
        assertTrue(summary.items().isEmpty());

        List<SkillMathUtil.RoleRequirement> zeroWeights = List.of(
            new SkillMathUtil.RoleRequirement(1, "Core Java", "Lang", 3, 0.0, "CORE", 2, false, 0)
        );
        assertTrue(SkillMathUtil.evaluate(zeroWeights, "ASSESSED").noActiveRequirements());
    }

    @Test
    void distinguishesUnassessedFromConfirmedZero() {
        List<SkillMathUtil.RoleRequirement> reqs = List.of(
            new SkillMathUtil.RoleRequirement(1, "Core Java", "Lang", 4, 2.0, "CRITICAL", null, false, 1),
            new SkillMathUtil.RoleRequirement(2, "JDBC", "Server", 4, 2.0, "CRITICAL", 0, false, 0)
        );
        SkillMathUtil.AnalysisSummary summary = SkillMathUtil.evaluate(reqs, "ASSESSED");
        assertFalse(summary.noActiveRequirements());
        assertEquals(1, summary.missingCount());
        assertEquals(1, summary.weakCount());
        assertEquals(0.0, summary.readinessPercent());

        SkillMathUtil.GapItem java = summary.items().stream().filter(i -> i.skillName().equals("Core Java")).findFirst().orElseThrow();
        SkillMathUtil.GapItem jdbc = summary.items().stream().filter(i -> i.skillName().equals("JDBC")).findFirst().orElseThrow();
        assertTrue(java.unassessed());
        assertFalse(java.confirmedZero());
        assertFalse(jdbc.unassessed());
        assertTrue(jdbc.confirmedZero());
        assertTrue(java.priorityScore() > jdbc.priorityScore(), "Prerequisite unlocking downstream skill must rank higher");
    }

    @Test
    void computesWeightedNormalizedReadinessAndCapsAt100() {
        List<SkillMathUtil.RoleRequirement> reqs = List.of(
            new SkillMathUtil.RoleRequirement(1, "Java", "Lang", 4, 3.0, "CRITICAL", 5, false, 0), // capped at 1.0
            new SkillMathUtil.RoleRequirement(2, "SQL", "DB", 4, 1.0, "CORE", 2, false, 0),       // 0.5
            new SkillMathUtil.RoleRequirement(3, "Unused", "Other", 0, 5.0, "OPTIONAL", 0, false, 0) // excluded
        );
        SkillMathUtil.AnalysisSummary summary = SkillMathUtil.evaluate(reqs, "ASSESSED");
        assertEquals(4.0, summary.totalWeight());
        assertEquals(87.5, summary.readinessPercent());
        assertEquals(100.0, summary.coveragePercent());
    }

    @Test
    void verifiedBasisIgnoresUnverifiedAssessedSkills() {
        List<SkillMathUtil.RoleRequirement> reqs = List.of(
            new SkillMathUtil.RoleRequirement(1, "Java", "Lang", 4, 2.0, "CRITICAL", 4, false, 0),
            new SkillMathUtil.RoleRequirement(2, "SQL", "DB", 4, 2.0, "CRITICAL", null, true, 0)
        );
        SkillMathUtil.AnalysisSummary summary = SkillMathUtil.evaluate(reqs, "VERIFIED");
        assertEquals(50.0, summary.readinessPercent());
    }
}
