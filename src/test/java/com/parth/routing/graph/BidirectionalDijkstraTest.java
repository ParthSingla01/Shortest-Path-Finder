package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BidirectionalDijkstraTest {

    private RoadGraph graph() {
        // 0 -> 1 -> 2 -> 3 costs 9.
        // There are also longer alternatives 0 -> 2 and 0 -> 3.
        return new RoadGraph(
                4, 5,
                new int[]{0, 3, 4, 5, 5},
                new int[]{1, 2, 3, 2, 3},
                new float[]{2, 10, 100, 3, 4},
                new float[]{2, 10, 100, 3, 4},
                new double[]{0, 0, 0, 0},
                new double[]{0, 0, 0, 0}
        );
    }

    @Test
    void matchesDijkstraOnDirectedGraph() {
        RoadGraph graph = graph();
        RoadGraph reverse = ReverseGraph.build(graph);

        Dijkstra.Result expected = Dijkstra.shortestPath(graph, 0, 3)
                .orElseThrow();
        Dijkstra.Result actual =
                BidirectionalDijkstra.shortestPath(graph, reverse, 0, 3)
                        .orElseThrow();

        assertEquals(expected.distanceMeters(), actual.distanceMeters(), 0.0001);
        assertEquals(9.0, actual.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 2, 3), actual.path());
    }

    @Test
    void returnsEmptyWhenDestinationIsUnreachable() {
        RoadGraph graph = graph();

        assertTrue(BidirectionalDijkstra.shortestPath(
                graph, ReverseGraph.build(graph), 3, 0).isEmpty());
    }

    @Test
    void handlesStartEqualToDestination() {
        RoadGraph graph = graph();

        Dijkstra.Result result = BidirectionalDijkstra.shortestPath(
                graph, ReverseGraph.build(graph), 2, 2).orElseThrow();

        assertEquals(0.0, result.distanceMeters(), 0.0001);
        assertEquals(List.of(2), result.path());
    }

    @Test
    void rejectsInvalidNodeIndex() {
        RoadGraph graph = graph();
        RoadGraph reverse = ReverseGraph.build(graph);

        assertThrows(IllegalArgumentException.class,
                () -> BidirectionalDijkstra.shortestPath(graph, reverse, -1, 3));
    }

    @Test
    void rejectsMismatchedGraphDimensions() {
        RoadGraph graph = graph();
        RoadGraph empty = new RoadGraph(
                0, 0, new int[]{0}, new int[]{},
                new float[]{}, new float[]{}, new double[]{}, new double[]{}
        );

        assertThrows(IllegalArgumentException.class,
                () -> BidirectionalDijkstra.shortestPath(graph, empty, 0, 3));
    }
}