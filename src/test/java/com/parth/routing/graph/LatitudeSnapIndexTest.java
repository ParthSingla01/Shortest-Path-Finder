package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LatitudeSnapIndexTest {

    private RoadGraph graph() {
        return new RoadGraph(
                6, 0,
                new int[]{0, 0, 0, 0, 0, 0, 0},
                new int[]{},
                new float[]{},
                new float[]{},
                new double[]{12.97, 12.98, 13.00, 0.0, 51.5, 12.97},
                new double[]{77.60, 77.61, 77.62, 179.9, -0.1, 77.60}
        );
    }

    @Test
    void matchesLinearSnapperForRandomCoordinates() {
        RoadGraph graph = graph();
        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);
        Random random = new Random(2026);

        for (int i = 0; i < 200; i++) {
            double lat = -90 + random.nextDouble() * 180;
            double lng = -180 + random.nextDouble() * 360;

            int expected = NodeSnapper.nearestNode(graph, lat, lng).orElseThrow();
            int actual = index.nearestNode(lat, lng).orElseThrow();

            assertEquals(expected, actual, "Mismatch for " + lat + ", " + lng);
        }
    }

    @Test
    void choosesFirstNodeWhenCoordinatesAreIdentical() {
        LatitudeSnapIndex index = new LatitudeSnapIndex(graph());

        assertEquals(0, index.nearestNode(12.97, 77.60).orElseThrow());
    }

    @Test
    void rejectsInvalidCoordinates() {
        LatitudeSnapIndex index = new LatitudeSnapIndex(graph());

        assertThrows(IllegalArgumentException.class,
                () -> index.nearestNode(91, 77));
        assertThrows(IllegalArgumentException.class,
                () -> index.nearestNode(12, Double.NaN));
    }

    @Test
    void returnsEmptyForEmptyGraph() {
        RoadGraph empty = new RoadGraph(
                0, 0, new int[]{0}, new int[]{},
                new float[]{}, new float[]{}, new double[]{}, new double[]{}
        );

        assertTrue(new LatitudeSnapIndex(empty)
                .nearestNode(12.97, 77.60).isEmpty());
    }
}