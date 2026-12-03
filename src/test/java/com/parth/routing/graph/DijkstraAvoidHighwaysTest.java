package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DijkstraAvoidHighwaysTest {

    private RoadGraph graph(byte[] flags) {
        // Highway route: 0 -> 1 -> 3 = 2 m, 2 s
        // Local route:   0 -> 2 -> 3 = 5 m, 10 s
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
    void distanceModeAvoidsHighwayEdges() {
        RoadGraph graph = classifiedGraph();

        Dijkstra.Result normal = Dijkstra.shortestPath(graph, 0, 3)
                .orElseThrow();
        Dijkstra.Result avoided = Dijkstra.shortestPath(graph, 0, 3, true)
                .orElseThrow();

        assertEquals(2.0, normal.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 3), normal.path());
        assertEquals(5.0, avoided.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 2, 3), avoided.path());
    }

    @Test
    void timeModeAvoidsHighwayEdges() {
        RoadGraph graph = classifiedGraph();

        Dijkstra.TimeResult normal = Dijkstra.shortestTravelTime(graph, 0, 3)
                .orElseThrow();
        Dijkstra.TimeResult avoided =
                Dijkstra.shortestTravelTime(graph, 0, 3, true).orElseThrow();

        assertEquals(2.0, normal.timeSeconds(), 0.0001);
        assertEquals(10.0, avoided.timeSeconds(), 0.0001);
        assertEquals(List.of(0, 2, 3), avoided.path());
    }

    @Test
    void returnsEmptyWhenOnlyHighwayRouteExists() {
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

        assertTrue(Dijkstra.shortestPath(graph, 0, 1, true).isEmpty());
        assertTrue(Dijkstra.shortestTravelTime(graph, 0, 1, true).isEmpty());
    }

    @Test
    void rejectsAvoidanceWhenFlagsAreUnknown() {
        RoadGraph legacy = graph(null);

        assertThrows(IllegalStateException.class,
                () -> Dijkstra.shortestPath(legacy, 0, 3, true));
        assertThrows(IllegalStateException.class,
                () -> Dijkstra.shortestTravelTime(legacy, 0, 3, true));
    }

    @Test
    void defaultRoutingStillWorksWithLegacyGraph() {
        RoadGraph legacy = graph(null);

        Dijkstra.Result result = Dijkstra.shortestPath(legacy, 0, 3)
                .orElseThrow();

        assertEquals(2.0, result.distanceMeters(), 0.0001);
        assertEquals(List.of(0, 1, 3), result.path());
    }
}