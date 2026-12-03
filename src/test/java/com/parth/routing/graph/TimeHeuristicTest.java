package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimeHeuristicTest {

    @Test
    void factorDoesNotExceedAnEdgeTimePerMeter() {
        RoadGraph graph = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{100},
                new float[]{20},
                new double[]{12.970, 12.971},
                new double[]{77.600, 77.600}
        );

        double meters = GraphLoader.haversineMeters(
                graph.lat[0], graph.lng[0], graph.lat[1], graph.lng[1]);

        double factor = TimeHeuristic.scaleFor(graph);

        assertTrue(factor > 0);
        assertTrue(factor <= graph.time[0] / meters);
    }

    @Test
    void zeroTimeEdgeProducesZeroFactor() {
        RoadGraph graph = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{100},
                new float[]{0},
                new double[]{12.970, 12.971},
                new double[]{77.600, 77.600}
        );

        assertEquals(0.0, TimeHeuristic.scaleFor(graph), 0.0);
    }

    @Test
    void emptyGraphProducesZeroFactor() {
        RoadGraph graph = new RoadGraph(
                0, 0,
                new int[]{0},
                new int[]{},
                new float[]{},
                new float[]{},
                new double[]{},
                new double[]{}
        );

        assertEquals(0.0, TimeHeuristic.scaleFor(graph), 0.0);
    }
}