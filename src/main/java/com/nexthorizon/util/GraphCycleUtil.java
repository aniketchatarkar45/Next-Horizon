package com.nexthorizon.util;

import java.util.*;

/**
 * Dependency graph helper (Module 14).
 * Prevents self-referencing edges, duplicate edges, and cycles (DFS),
 * and produces a deterministic topological learning order (Kahn's algorithm).
 */
public final class GraphCycleUtil {
    private GraphCycleUtil() {
    }

    public record Edge(long skillId, long prerequisiteId) {
    }

    /**
     * Checks whether adding edge (prerequisiteId -> skillId) introduces a self-loop,
     * duplicate, or circular dependency.
     */
    public static boolean wouldCreateCycle(List<Edge> existingEdges, long skillId, long prerequisiteId) {
        if (skillId == prerequisiteId) {
            return true;
        }
        // Build adjacency: prerequisite -> list of dependent skills
        Map<Long, List<Long>> adj = new HashMap<>();
        for (Edge e : existingEdges) {
            adj.computeIfAbsent(e.prerequisiteId(), k -> new ArrayList<>()).add(e.skillId());
        }
        adj.computeIfAbsent(prerequisiteId, k -> new ArrayList<>()).add(skillId);

        // Check if prerequisiteId is reachable from skillId (cycle back to start)
        Set<Long> visited = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(skillId);
        while (!stack.isEmpty()) {
            long current = stack.pop();
            if (current == prerequisiteId) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (long next : adj.getOrDefault(current, List.of())) {
                stack.push(next);
            }
        }
        return false;
    }

    public static boolean isDuplicate(List<Edge> existingEdges, long skillId, long prerequisiteId) {
        for (Edge e : existingEdges) {
            if (e.skillId() == skillId && e.prerequisiteId() == prerequisiteId) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns skills ordered so every prerequisite appears before dependent skills.
     */
    public static List<Long> topologicalOrder(Set<Long> skillIds, List<Edge> edges) {
        Map<Long, Set<Long>> adj = new HashMap<>();
        Map<Long, Integer> inDegree = new HashMap<>();
        for (Long id : skillIds) {
            inDegree.put(id, 0);
            adj.put(id, new LinkedHashSet<>());
        }
        for (Edge e : edges) {
            if (skillIds.contains(e.skillId()) && skillIds.contains(e.prerequisiteId())
                && adj.get(e.prerequisiteId()).add(e.skillId())) {
                inDegree.put(e.skillId(), inDegree.get(e.skillId()) + 1);
            }
        }
        PriorityQueue<Long> queue = new PriorityQueue<>();
        for (Map.Entry<Long, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.add(entry.getKey());
            }
        }
        List<Long> order = new ArrayList<>();
        while (!queue.isEmpty()) {
            long u = queue.poll();
            order.add(u);
            for (long v : adj.getOrDefault(u, Set.of())) {
                int updated = inDegree.get(v) - 1;
                inDegree.put(v, updated);
                if (updated == 0) {
                    queue.add(v);
                }
            }
        }
        // If cycle existed in pre-existing data, append any unvisited deterministically
        if (order.size() < skillIds.size()) {
            List<Long> remaining = new ArrayList<>(skillIds);
            remaining.removeAll(order);
            Collections.sort(remaining);
            order.addAll(remaining);
        }
        return order;
    }
}
