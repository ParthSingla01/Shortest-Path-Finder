package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AStarTest {

    private RoadGraph graph() {
        double[] lat = {12.970, 12.970, 12.980, 12.970};
        double[] lng = {77.600, 77.610, 77.600, 77.620};

        // Edges: 0 -> 1, 0 -> 2, 1 -> 3, 2 -> 3.
        // Derive weights from coordinates for a realistic distance heuristic.
        float[] dist = {
                distance(lat, lng, 0, 1),
                distance(lat, lng, 0, 2),
                distance(lat, lng, 1, 3),
                distance(lat, lng, 2, 3)
        };

        return new RoadGraph(
                4, 4,
                new int[]{0, 2, 3, 4, 4},
                new int[]{1, 2, 3, 3},
                dist,
                dist.clone(),
                lat,
                lng
        );
    }

    private float distance(double[] lat, double[] lng, int a, int b) {
        return (float) GraphLoader.haversineMeters(
                lat[a], lng[a], lat[b], lng[b]);
    }

    @Test
    void matchesDijkstraDistance() {
        RoadGraph graph = graph();

        Dijkstra.Result expected = Dijkstra.shortestPath(graph, 0, 3)
                .orElseThrow();
        Dijkstra.Result actual = AStar.shortestPath(graph, 0, 3)
                .orElseThrow();

        assertEquals(expected.distanceMeters(), actual.distanceMeters(), 0.001);
        assertEquals(expected.path(), actual.path());
    }

    @Test
    void handlesStartEqualToDestination() {
        Dijkstra.Result result = AStar.shortestPath(graph(), 1, 1)
                .orElseThrow();

        assertEquals(0.0, result.distanceMeters(), 0.001);
        assertEquals(java.util.List.of(1), result.path());
    }

    @Test
    void returnsEmptyForUnreachableDestination() {
        assertTrue(AStar.shortestPath(graph(), 3, 0).isEmpty());
    }

    @Test
    void rejectsInvalidNodeIndices() {
        assertThrows(IllegalArgumentException.class,
                () -> AStar.shortestPath(graph(), -1, 3));
        assertThrows(IllegalArgumentException.class,
                () -> AStar.shortestPath(graph(), 0, 4));
    }
}