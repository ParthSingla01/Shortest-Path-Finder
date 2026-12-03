package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DijkstraTest {

    /*
     * Directed graph, edge weights in meters:
     *
     * 0 --2--> 1 --3--> 2 --4--> 3
     *  \---------------10----> 2
     *
     * Shortest route from 0 to 3: 0 -> 1 -> 2 -> 3
     * Total distance: 2 + 3 + 4 = 9 meters
     */
    private RoadGraph graph() {
        return new RoadGraph(
                4, 4,
                new int[]{0, 2, 3, 4, 4}, // head
                new int[]{1, 2, 2, 3},    // to
                new float[]{2, 10, 3, 4}, // distance
                new float[]{2, 10, 3, 4}, // time; unused here
                new double[]{0, 0, 0, 0}, // latitude
                new double[]{0, 0, 0, 0}  // longitude
        );
    }

    @Test
    void findsShortestDistanceAndPath() {
        Dijkstra.Result result = Dijkstra.shortestPath(graph(), 0, 3)
                .orElseThrow();

        assertEquals(9.0, result.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 2, 3), result.path());
    }

    @Test
    void returnsEmptyWhenDestinationIsUnreachable() {
        assertTrue(Dijkstra.shortestPath(graph(), 3, 0).isEmpty());
    }

    @Test
    void returnsZeroDistanceWhenStartEqualsDestination() {
        Dijkstra.Result result = Dijkstra.shortestPath(graph(), 2, 2)
                .orElseThrow();

        assertEquals(0.0, result.distanceMeters(), 0.0001);
        assertEquals(List.of(2), result.path());
    }

    @Test
    void rejectsInvalidNodeIndices() {
        assertThrows(IllegalArgumentException.class,
                () -> Dijkstra.shortestPath(graph(), -1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> Dijkstra.shortestPath(graph(), 0, 4));
    }
}