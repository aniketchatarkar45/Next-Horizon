package com.nexthorizon;

import com.nexthorizon.util.GraphCycleUtil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GraphCycleUtilTest {

    @Test
    void detectsSelfLoopAndMultiHopCycle() {
        List<GraphCycleUtil.Edge> existing = List.of(
            new GraphCycleUtil.Edge(2, 1), // 1 -> 2
            new GraphCycleUtil.Edge(3, 2)  // 2 -> 3
        );
        assertTrue(GraphCycleUtil.wouldCreateCycle(existing, 1, 1)); // self-loop
        assertTrue(GraphCycleUtil.wouldCreateCycle(existing, 1, 2)); // 2-node cycle
        assertTrue(GraphCycleUtil.wouldCreateCycle(existing, 1, 3)); // 3-node cycle
        assertFalse(GraphCycleUtil.wouldCreateCycle(existing, 4, 3)); // valid extension
    }

    @Test
    void detectsDuplicateEdge() {
        List<GraphCycleUtil.Edge> existing = List.of(new GraphCycleUtil.Edge(2, 1));
        assertTrue(GraphCycleUtil.isDuplicate(existing, 2, 1));
        assertFalse(GraphCycleUtil.isDuplicate(existing, 1, 2));
    }

    @Test
    void topologicalOrderPlacesPrerequisitesFirst() {
        List<GraphCycleUtil.Edge> edges = List.of(
            new GraphCycleUtil.Edge(2, 1), // Core Java (1) before JDBC (2)
            new GraphCycleUtil.Edge(3, 2)  // JDBC (2) before Servlets (3)
        );
        List<Long> order = GraphCycleUtil.topologicalOrder(Set.of(1L, 2L, 3L), edges);
        assertEquals(List.of(1L, 2L, 3L), order);
    }
}
