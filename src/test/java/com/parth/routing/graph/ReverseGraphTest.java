package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReverseGraphTest {

    @Test
    void reversesDirectedEdgesAndPreservesWeights() {
        // Original: 0 -> 1 (2), 0 -> 2 (10), 1 -> 2 (3)
        RoadGraph original = new RoadGraph(
                3, 3,
                new int[]{0, 2, 3, 3},
                new int[]{1, 2, 2},
                new float[]{2, 10, 3},
                new float[]{20, 100, 30},
                new double[]{12.97, 12.98, 12.99},
                new double[]{77.60, 77.61, 77.62}
        );

        RoadGraph reversed = ReverseGraph.build(original);

        // Reversed: 1 -> 0 (2), 2 -> 0 (10), 2 -> 1 (3)
        assertEquals(3, reversed.nodeCount);
        assertEquals(3, reversed.edgeCount);
        assertArrayEquals(new int[]{0, 0, 1, 3}, reversed.head);
        assertArrayEquals(new int[]{0, 0, 1}, reversed.to);
        assertArrayEquals(new float[]{2, 10, 3}, reversed.dist);
        assertArrayEquals(new float[]{20, 100, 30}, reversed.time);

        // Building the reverse should not change the original.
        assertArrayEquals(new int[]{0, 2, 3, 3}, original.head);
        assertArrayEquals(new int[]{1, 2, 2}, original.to);
    }

    @Test
    void handlesEmptyGraph() {
        RoadGraph empty = new RoadGraph(
                0, 0,
                new int[]{0},
                new int[]{},
                new float[]{},
                new float[]{},
                new double[]{},
                new double[]{}
        );

        RoadGraph reversed = ReverseGraph.build(empty);

        assertEquals(0, reversed.nodeCount);
        assertEquals(0, reversed.edgeCount);
        assertArrayEquals(new int[]{0}, reversed.head);
    }
}