package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class MetroAirportRouteDiagnosticTest {

    @Test
    void inspectRoutesBetweenCityAndAirportArea() throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(Path.of(
                "data/bangalore-metro-airport-261130-classified.bin"));

        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);

        int city = index.nearestNode(12.9782941, 77.6386519)
                .orElseThrow();

        int airport = index.nearestNode(13.1989, 77.7056)
                .orElseThrow();

        inspect(graph, "City -> airport area", city, airport, false);
        inspect(graph, "Airport area -> city", airport, city, false);
        inspect(graph, "City -> airport area", city, airport, true);
        inspect(graph, "Airport area -> city", airport, city, true);
    }

    private void inspect(
            RoadGraph graph,
            String label,
            int start,
            int end,
            boolean avoidHighways) {

        var result = Dijkstra.shortestPath(
                graph, start, end, avoidHighways);

        if (result.isEmpty()) {
            System.out.printf(
                    "%s, avoidHighways=%s: NO ROUTE%n",
                    label, avoidHighways);
            return;
        }

        var route = result.orElseThrow();
        List<Integer> path = route.path();

        assertFalse(path.isEmpty());
        assertEquals(start, path.get(0).intValue());
        assertEquals(end, path.get(path.size() - 1).intValue());

        // Verify that each path step is an allowed directed graph edge.
        double checkedDistance = 0;

        for (int i = 0; i + 1 < path.size(); i++) {
            int from = path.get(i);
            int to = path.get(i + 1);
            double bestEdge = Double.POSITIVE_INFINITY;

            for (int edge = graph.head[from];
                 edge < graph.head[from + 1];
                 edge++) {

                if (graph.to[edge] != to) continue;

                boolean isHighway =
                        (graph.roadFlags[edge] & RoadGraph.FLAG_HIGHWAY) != 0;

                if (avoidHighways && isHighway) continue;

                bestEdge = Math.min(bestEdge, graph.dist[edge]);
            }

            assertTrue(
                    Double.isFinite(bestEdge),
                    "Missing or excluded edge: " + from + " -> " + to);

            checkedDistance += bestEdge;
        }

        assertEquals(checkedDistance, route.distanceMeters(), 0.01);

        System.out.printf(
                "%s, avoidHighways=%s: %.2f km, %,d path nodes%n",
                label, avoidHighways,
                route.distanceMeters() / 1000.0, path.size());
    }
}