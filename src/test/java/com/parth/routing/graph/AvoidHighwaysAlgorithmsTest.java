package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AvoidHighwaysAlgorithmsTest {

    private RoadGraph graph(byte[] flags) {
        // Highway: 0 -> 1 -> 3 = 2 m, 2 s
        // Local:   0 -> 2 -> 3 = 5 m, 10 s
        // Identical coordinates give A* a zero heuristic for this fixture.
        return new RoadGraph(
                4, 4,
                new int[]{0, 2, 3, 4, 4},
                new int[]{1, 2, 3, 3},
                new float[]{1, 2, 1, 3},
                new float[]{1, 4, 1, 6},
                new double[]{0, 0, 0, 0},
                new double[]{0, 0, 0, 0},
                flags
        );
    }

    private RoadGraph classifiedGraph() {
        return graph(new byte[]{
                RoadGraph.FLAG_HIGHWAY, 0,
                RoadGraph.FLAG_HIGHWAY, 0
        });
    }

    @Test
    void distanceRoutingUsesLocalRouteWhenAvoidingHighways() {
        RoadGraph graph = classifiedGraph();
        RoadGraph reverse = ReverseGraph.build(graph);

        var dijkstra = Dijkstra.shortestPath(graph, 0, 3, true).orElseThrow();
        var astar = AStar.shortestPath(graph, 0, 3, true).orElseThrow();
        var bidi = BidirectionalDijkstra.shortestPath(
                graph, reverse, 0, 3, true).orElseThrow();

        assertEquals(5.0, dijkstra.distanceMeters(), 0.0001);
        assertEquals(dijkstra.distanceMeters(), astar.distanceMeters(), 0.0001);
        assertEquals(dijkstra.distanceMeters(), bidi.distanceMeters(), 0.0001);

        assertEquals(List.of(0, 2, 3), astar.path());
        assertEquals(List.of(0, 2, 3), bidi.path());
    }

    @Test
    void timeRoutingUsesLocalRouteWhenAvoidingHighways() {
        RoadGraph graph = classifiedGraph();
        RoadGraph reverse = ReverseGraph.build(graph);

        var dijkstra =
                Dijkstra.shortestTravelTime(graph, 0, 3, true).orElseThrow();
        var astar =
                AStar.shortestTravelTime(graph, 0, 3, true).orElseThrow();
        var bidi = BidirectionalDijkstra.shortestTravelTime(
                graph, reverse, 0, 3, true).orElseThrow();

        assertEquals(10.0, dijkstra.timeSeconds(), 0.0001);
        assertEquals(dijkstra.timeSeconds(), astar.timeSeconds(), 0.0001);
        assertEquals(dijkstra.timeSeconds(), bidi.timeSeconds(), 0.0001);

        assertEquals(List.of(0, 2, 3), astar.path());
        assertEquals(List.of(0, 2, 3), bidi.path());
    }

    @Test
    void defaultRoutingStillUsesShorterHighway() {
        RoadGraph graph = classifiedGraph();
        RoadGraph reverse = ReverseGraph.build(graph);

        var astar = AStar.shortestPath(graph, 0, 3).orElseThrow();
        var bidi = BidirectionalDijkstra.shortestPath(
                graph, reverse, 0, 3).orElseThrow();

        assertEquals(2.0, astar.distanceMeters(), 0.0001);
        assertEquals(2.0, bidi.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 3), astar.path());
        assertEquals(List.of(0, 1, 3), bidi.path());
    }

    @Test
    void returnsEmptyWhenHighwayIsTheOnlyRoute() {
        RoadGraph graph = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{1},
                new float[]{1},
                new double[]{0, 0},
                new double[]{0, 0},
                new byte[]{RoadGraph.FLAG_HIGHWAY}
        );
        RoadGraph reverse = ReverseGraph.build(graph);

        assertTrue(AStar.shortestPath(graph, 0, 1, true).isEmpty());
        assertTrue(AStar.shortestTravelTime(graph, 0, 1, true).isEmpty());
        assertTrue(BidirectionalDijkstra.shortestPath(
                graph, reverse, 0, 1, true).isEmpty());
        assertTrue(BidirectionalDijkstra.shortestTravelTime(
                graph, reverse, 0, 1, true).isEmpty());
    }

    @Test
    void rejectsAvoidanceWhenClassificationsAreUnknown() {
        RoadGraph legacy = graph(null);
        RoadGraph reverse = ReverseGraph.build(legacy);

        assertThrows(IllegalStateException.class,
                () -> AStar.shortestPath(legacy, 0, 3, true));
        assertThrows(IllegalStateException.class,
                () -> AStar.shortestTravelTime(legacy, 0, 3, true));
        assertThrows(IllegalStateException.class,
                () -> BidirectionalDijkstra.shortestPath(
                        legacy, reverse, 0, 3, true));
        assertThrows(IllegalStateException.class,
                () -> BidirectionalDijkstra.shortestTravelTime(
                        legacy, reverse, 0, 3, true));
    }

    @Test
    void bidirectionalRejectsReverseGraphWithoutFlags() {
        RoadGraph graph = classifiedGraph();
        RoadGraph unclassifiedReverse = ReverseGraph.build(graph(null));

        assertThrows(IllegalStateException.class,
                () -> BidirectionalDijkstra.shortestPath(
                        graph, unclassifiedReverse, 0, 3, true));
    }
}