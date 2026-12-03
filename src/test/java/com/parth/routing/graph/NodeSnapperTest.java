package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NodeSnapperTest {

    private RoadGraph graph() {
        return new RoadGraph(
                3, 0,
                new int[]{0, 0, 0, 0},
                new int[]{},
                new float[]{},
                new float[]{},
                new double[]{12.97, 12.98, 13.00},
                new double[]{77.60, 77.61, 77.62}
        );
    }

    @Test
    void findsNearestNode() {
        int node = NodeSnapper.nearestNode(graph(), 12.981, 77.611)
                .orElseThrow();

        assertEquals(1, node);
    }

    @Test
    void findsExactNode() {
        int node = NodeSnapper.nearestNode(graph(), 12.97, 77.60)
                .orElseThrow();

        assertEquals(0, node);
    }

    @Test
    void returnsEmptyForEmptyGraph() {
        RoadGraph empty = new RoadGraph(
                0, 0,
                new int[]{0},
                new int[]{},
                new float[]{},
                new float[]{},
                new double[]{},
                new double[]{}
        );

        assertTrue(NodeSnapper.nearestNode(empty, 12.97, 77.60).isEmpty());
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> NodeSnapper.nearestNode(graph(), 91, 77));
        assertThrows(IllegalArgumentException.class,
                () -> NodeSnapper.nearestNode(graph(), 12, 181));
        assertThrows(IllegalArgumentException.class,
                () -> NodeSnapper.nearestNode(graph(), Double.NaN, 77));
    }
}