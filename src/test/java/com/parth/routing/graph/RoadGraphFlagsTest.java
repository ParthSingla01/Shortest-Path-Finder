package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoadGraphFlagsTest {

    private RoadGraph graphWithFlags(byte[] flags) {
        return new RoadGraph(
                3, 2,
                new int[]{0, 2, 2, 2},
                new int[]{1, 2},
                new float[]{100, 200},
                new float[]{10, 20},
                new double[]{0, 0, 0},
                new double[]{0, 0, 0},
                flags
        );
    }

    @Test
    void identifiesFlaggedEdges() {
        RoadGraph graph = graphWithFlags(
                new byte[]{RoadGraph.FLAG_HIGHWAY, 0});

        assertTrue(graph.hasRoadFlags());
        assertTrue(graph.isHighway(0));
        assertFalse(graph.isHighway(1));
    }

    @Test
    void oldConstructorMarksClassificationsUnknown() {
        RoadGraph graph = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{100},
                new float[]{10},
                new double[]{0, 0},
                new double[]{0, 0}
        );

        assertFalse(graph.hasRoadFlags());
        assertThrows(IllegalStateException.class, () -> graph.isHighway(0));
    }

    @Test
    void rejectsWrongFlagArrayLength() {
        assertThrows(IllegalArgumentException.class,
                () -> graphWithFlags(new byte[]{0}));
    }

    @Test
    void rejectsInvalidEdgeIndex() {
        RoadGraph graph = graphWithFlags(new byte[]{0, 0});

        assertThrows(IndexOutOfBoundsException.class, () -> graph.isHighway(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> graph.isHighway(2));
    }
}