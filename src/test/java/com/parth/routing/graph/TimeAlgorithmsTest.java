package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TimeAlgorithmsTest {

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
    void allAlgorithmsFindTheFastestRoute() {
        RoadGraph graph = graph();
        RoadGraph reverse = ReverseGraph.build(graph);

        var dijkstra = Dijkstra.shortestTravelTime(graph, 0, 3).orElseThrow();
        var astar = AStar.shortestTravelTime(graph, 0, 3).orElseThrow();
        var bidirectional = BidirectionalDijkstra
                .shortestTravelTime(graph, reverse, 0, 3).orElseThrow();

        for (var result : List.of(dijkstra, astar, bidirectional)) {
            assertEquals(20.0, result.timeSeconds(), 0.0001);
            assertEquals(List.of(0, 2, 3), result.path());
        }
    }

    @Test
    void allAlgorithmsRespectDirection() {
        RoadGraph graph = graph();
        RoadGraph reverse = ReverseGraph.build(graph);

        assertTrue(Dijkstra.shortestTravelTime(graph, 3, 0).isEmpty());
        assertTrue(AStar.shortestTravelTime(graph, 3, 0).isEmpty());
        assertTrue(BidirectionalDijkstra
                .shortestTravelTime(graph, reverse, 3, 0).isEmpty());
    }
}