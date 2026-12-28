
package com.nexthorizon.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class SkillMathUtil {

    private SkillMathUtil() {
    }

    public record RoleRequirement(
        long skillId,
        String skillName,
        String categoryName,
        int requiredLevel,
        double weight,
        String importance,
        Integer assessedLevel,
        boolean hasVerifiedEvidence,
        int downstreamUnlockCount
    ) {
    }

    public record GapItem(
        long skillId,
        String skillName,
        String categoryName,
        int requiredLevel,
        Integer userProficiency,
        boolean unassessed,
        boolean confirmedZero,
        int gap,
        double weight,
        String importance,
        String status,
        boolean verified,
        double priorityScore,
        String priorityLevel,
        String rationale
    ) {
    }

    public record AnalysisSummary(
        boolean noActiveRequirements,
        double totalWeight,
        double readinessPercent,
        double coveragePercent,
        int strongCount,
        int weakCount,
        int missingCount,
        int completedCount,
        List<GapItem> items
    ) {
    }

    public static int computeGap(int requiredLevel, Integer userLevel) {
        if (requiredLevel <= 0) {
            return 0;
        }

        int effective = userLevel == null ? 0 : Math.max(0, userLevel);
        return Math.max(0, requiredLevel - effective);
    }

    public static double importanceMultiplier(String importance) {
        if (importance == null) return 1.0;

        return switch (importance.trim().toUpperCase()) {
            case "CRITICAL" -> 1.4;
            case "CORE" -> 1.15;
            case "OPTIONAL" -> 0.8;
            default -> 1.0;
        };
    }

    public static int scoreToProficiencyLevel(double scorePercent) {
        double clamped = Math.max(0, Math.min(100, scorePercent));

        if (clamped >= 90) return 5;
        if (clamped >= 75) return 4;
        if (clamped >= 55) return 3;
        if (clamped >= 35) return 2;
        if (clamped >= 15) return 1;

        return 0;
    }

    public static AnalysisSummary evaluate(
        List<RoleRequirement> requirements,
        String basis
    ) {
        List<RoleRequirement> active = new ArrayList<>();
        double totalWeight = 0.0;

        for (RoleRequirement req : requirements) {
            // Exclude R = 0 from gap and readiness calculations.
            if (req.requiredLevel() > 0 && req.weight() >= 0) {
                active.add(req);
                totalWeight += req.weight();
            }
        }

        // No Active Requirements when total required weight is zero.
        if (active.isEmpty() || totalWeight == 0.0) {
            return new AnalysisSummary(
                true, 0.0, 0.0, 0.0,
                0, 0, 0, 0, List.of()
            );
        }

        double weightedAchieved = 0.0;
        double coveredWeight = 0.0;

        int strongCount = 0;
        int weakCount = 0;
        int missingCount = 0;
        int completedCount = 0;

        List<GapItem> items = new ArrayList<>();

        for (RoleRequirement req : active) {

            Integer effectiveUser;

            // FIX: Avoid ternary auto-unboxing of a nullable Integer.
            if ("VERIFIED".equalsIgnoreCase(basis)) {

                if (req.hasVerifiedEvidence()) {
                    effectiveUser = Integer.valueOf(req.requiredLevel());

                } else if (
                    req.assessedLevel() != null
                    && req.assessedLevel() == 0
                ) {
                    effectiveUser = Integer.valueOf(0);

                } else {
                    effectiveUser = null;
                }

            } else {
                effectiveUser = req.assessedLevel();
            }

            boolean unassessed = effectiveUser == null;
            boolean confirmedZero = !unassessed && effectiveUser == 0;

            int u = unassessed ? 0 : Math.max(0, effectiveUser);

            int gap = computeGap(req.requiredLevel(), u);

            double ratio = Math.min(
                1.0,
                (double) u / (double) req.requiredLevel()
            );

            weightedAchieved += req.weight() * ratio;

            if (!unassessed && u > 0) {
                coveredWeight += req.weight();
            }

            String status;

            if (gap == 0) {
                status = "COMPLETED";
                completedCount++;
                strongCount++;

            } else if (unassessed) {
                status = "MISSING_UNASSESSED";
                missingCount++;

            } else if (confirmedZero) {
                status = "CONFIRMED_ZERO";
                weakCount++;

            } else {
                status = "PARTIAL_GAP";
                weakCount++;
            }

            double normalizedGap =
                (double) gap / (double) req.requiredLevel();

            double unlockBoost =
                1.0 + Math.min(req.downstreamUnlockCount() * 0.18, 0.72);

            double priorityScore = gap == 0
                ? 0.0
                : round2(
                    normalizedGap
                    * req.weight()
                    * importanceMultiplier(req.importance())
                    * unlockBoost
                    * 10.0
                );

            String priorityLevel = gap == 0
                ? "MET"
                : priorityScore >= 28.0
                    ? "HIGH"
                    : priorityScore >= 14.0
                        ? "MEDIUM"
                        : "LOW";

            String rationale = buildRationale(
                req,
                unassessed,
                confirmedZero,
                gap,
                priorityLevel
            );

            items.add(new GapItem(
                req.skillId(),
                req.skillName(),
                req.categoryName(),
                req.requiredLevel(),
                effectiveUser,
                unassessed,
                confirmedZero,
                gap,
                req.weight(),
                req.importance(),
                status,
                req.hasVerifiedEvidence(),
                priorityScore,
                priorityLevel,
                rationale
            ));
        }

        items.sort(
            Comparator.comparingDouble(GapItem::priorityScore).reversed()
                .thenComparing(
                    Comparator.comparingInt(GapItem::gap).reversed()
                )
                .thenComparing(GapItem::skillName)
        );

        double readiness = round2(
            (weightedAchieved / totalWeight) * 100.0
        );

        double coverage = round2(
            (coveredWeight / totalWeight) * 100.0
        );

        return new AnalysisSummary(
            false,
            round2(totalWeight),
            readiness,
            coverage,
            strongCount,
            weakCount,
            missingCount,
            completedCount,
            items
        );
    }

    private static String buildRationale(
        RoleRequirement req,
        boolean unassessed,
        boolean confirmedZero,
        int gap,
        String priorityLevel
    ) {
        if (gap == 0) {
            return "Meets target level "
                + req.requiredLevel()
                + " for this role requirement.";
        }

        StringBuilder sb = new StringBuilder();

        if (unassessed) {
            sb.append("Not yet assessed (missing measurement); gap of ")
                .append(gap)
                .append(" level(s). ");

        } else if (confirmedZero) {
            sb.append("Confirmed zero proficiency; requires +")
                .append(gap)
                .append(" level(s). ");

        } else {
            sb.append("Partial gap of ")
                .append(gap)
                .append(" level(s) (currently ")
                .append(req.assessedLevel())
                .append(" of ")
                .append(req.requiredLevel())
                .append("). ");
        }

        sb.append("Role importance: ")
            .append(req.importance())
            .append(" (weight ")
            .append(req.weight())
            .append(").");

        if (req.downstreamUnlockCount() > 0) {
            sb.append(" Unlocks ")
                .append(req.downstreamUnlockCount())
                .append(" downstream skill(s).");
        }

        if ("HIGH".equals(priorityLevel)) {
            sb.append(" Focus here first.");
        }

        return sb.toString();
    }

    public static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public static Map<String, Object> toDiffRow(
        String skillName,
        Integer oldLevel,
        Integer newLevel,
        Double oldWeight,
        Double newWeight
    ) {
        String change;

        if (oldLevel == null && newLevel != null) {
            change = "ADDED";

        } else if (oldLevel != null && newLevel == null) {
            change = "REMOVED";

        } else if (
            !java.util.Objects.equals(oldLevel, newLevel)
            || !java.util.Objects.equals(oldWeight, newWeight)
        ) {
            change = "MODIFIED";

        } else {
            change = "UNCHANGED";
        }

        return Map.of(
            "skillName", skillName,
            "changeType", change,
            "oldRequiredLevel", oldLevel == null ? 0 : oldLevel,
            "newRequiredLevel", newLevel == null ? 0 : newLevel,
            "oldWeight", oldWeight == null ? 0.0 : oldWeight,
            "newWeight", newWeight == null ? 0.0 : newWeight
        );
    }
}
