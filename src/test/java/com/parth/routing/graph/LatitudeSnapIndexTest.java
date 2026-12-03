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

    @Test
    @org.junit.jupiter.api.Tag("integration")
    void matchesLinearSnapperOnPreviousRoutePoints() throws Exception {
        java.nio.file.Path file = java.nio.file.Path.of("data/bangalore-graph.bin");

        org.junit.jupiter.api.Assumptions.assumeTrue(
                java.nio.file.Files.exists(file),
                "data/bangalore-graph.bin is missing"
        );

        RoadGraph graph = GraphLoader.loadBinary(file);
        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);

        double[][] points = {
                {12.975, 77.606},
                {12.9716, 77.5946}
        };

        System.out.printf("Graph: %,d nodes, %,d edges%n",
                graph.nodeCount, graph.edgeCount);

        for (double[] point : points) {
            int linear = NodeSnapper.nearestNode(
                    graph, point[0], point[1]).orElseThrow();
            int indexed = index.nearestNode(
                    point[0], point[1]).orElseThrow();

            double snapMeters = GraphLoader.haversineMeters(
                    point[0], point[1], graph.lat[linear], graph.lng[linear]);

            System.out.printf(
                    "Point %.6f, %.6f: linear=%d, indexed=%d, snap=%.3f m%n",
                    point[0], point[1], linear, indexed, snapMeters);

            assertEquals(linear, indexed);
        }
    }
}