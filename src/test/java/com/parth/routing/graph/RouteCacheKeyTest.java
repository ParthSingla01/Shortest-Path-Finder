package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteCacheKeyTest {

    private static final String GRAPH_A = "a".repeat(64);
    private static final String GRAPH_B = "b".repeat(64);

    @Test
    void identicalInputsProduceSameKey() {
        String first = RouteCacheKey.of(
                GRAPH_A, 10, 20, "dijkstra", "distance", false);
        String second = RouteCacheKey.of(
                GRAPH_A, 10, 20, "DIJKSTRA", "DISTANCE", false);

        assertEquals(first, second);
        assertTrue(first.startsWith("route:v1:"));
    }

    @Test
    void changingGraphChangesKey() {
        assertNotEquals(
                RouteCacheKey.of(GRAPH_A, 10, 20, "dijkstra", "distance", false),
                RouteCacheKey.of(GRAPH_B, 10, 20, "dijkstra", "distance", false));
    }

    @Test
    void directionMatters() {
        assertNotEquals(
                RouteCacheKey.of(GRAPH_A, 10, 20, "dijkstra", "distance", false),
                RouteCacheKey.of(GRAPH_A, 20, 10, "dijkstra", "distance", false));
    }

    @Test
    void algorithmModeAndAvoidanceEachChangeKey() {
        String baseline = RouteCacheKey.of(
                GRAPH_A, 10, 20, "dijkstra", "distance", false);

        assertNotEquals(baseline,
                RouteCacheKey.of(GRAPH_A, 10, 20, "astar", "distance", false));
        assertNotEquals(baseline,
                RouteCacheKey.of(GRAPH_A, 10, 20, "dijkstra", "time", false));
        assertNotEquals(baseline,
                RouteCacheKey.of(GRAPH_A, 10, 20, "dijkstra", "distance", true));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> RouteCacheKey.of(
                        "bad-hash", 10, 20, "dijkstra", "distance", false));
        assertThrows(IllegalArgumentException.class,
                () -> RouteCacheKey.of(
                        GRAPH_A, -1, 20, "dijkstra", "distance", false));
        assertThrows(IllegalArgumentException.class,
                () -> RouteCacheKey.of(
                        GRAPH_A, 10, 20, "unknown", "distance", false));
        assertThrows(IllegalArgumentException.class,
                () -> RouteCacheKey.of(
                        GRAPH_A, 10, 20, "dijkstra", "unknown", false));
    }
}