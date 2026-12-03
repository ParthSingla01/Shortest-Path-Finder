package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DijkstraTimeTest {

    private RoadGraph graph() {
        // Shorter but slower: 0 -> 1 -> 3 = 200 m, 100 s
        // Longer but faster:  0 -> 2 -> 3 = 300 m,  20 s
        return new RoadGraph(
                4, 4,
                new int[]{0, 2, 3, 4, 4},
                new int[]{1, 2, 3, 3},
                new float[]{100, 150, 100, 150},
                new float[]{50, 10, 50, 10},
                new double[]{0, 0, 0, 0},
                new double[]{0, 0, 0, 0}
        );
    }

    @Test
    void distanceAndTimeCanChooseDifferentRoutes() {
        RoadGraph graph = graph();

        Dijkstra.Result shortest = Dijkstra.shortestPath(graph, 0, 3)
                .orElseThrow();
        Dijkstra.TimeResult fastest = Dijkstra.shortestTravelTime(graph, 0, 3)
                .orElseThrow();

        assertEquals(200.0, shortest.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 3), shortest.path());

        assertEquals(20.0, fastest.timeSeconds(), 0.0001);
        assertEquals(List.of(0, 2, 3), fastest.path());
    }

    @Test
    void returnsEmptyForUnreachableDestination() {
        assertTrue(Dijkstra.shortestTravelTime(graph(), 3, 0).isEmpty());
    }

    @Test
    void handlesStartEqualToDestination() {
        Dijkstra.TimeResult result = Dijkstra.shortestTravelTime(graph(), 2, 2)
                .orElseThrow();

        assertEquals(0.0, result.timeSeconds(), 0.0001);
        assertEquals(List.of(2), result.path());
    }
}