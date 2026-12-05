package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class MetroAirportGraphInspectionTest {

    @Test
    void inspectNewGraphAndReferencePoints() throws Exception {
        Path file = Path.of(
                "data/bangalore-metro-airport-261130-classified.bin");

        assertTrue(Files.isRegularFile(file), "New graph binary is missing");

        RoadGraph graph = GraphLoader.loadBinary(file);

        assertTrue(graph.nodeCount > 0);
        assertTrue(graph.edgeCount > 0);
        assertTrue(graph.hasRoadFlags(), "Road classifications are missing");

        long highwayEdges = 0;

        for (int i = 0; i < graph.nodeCount; i++) {
            if (!Double.isFinite(graph.lat[i])
                    || !Double.isFinite(graph.lng[i])
                    || graph.lat[i] < -90 || graph.lat[i] > 90
                    || graph.lng[i] < -180 || graph.lng[i] > 180) {
                fail("Invalid coordinates at node " + i);
            }
        }

        for (int i = 0; i < graph.edgeCount; i++) {
            if (!Float.isFinite(graph.dist[i]) || graph.dist[i] < 0
                    || !Float.isFinite(graph.time[i]) || graph.time[i] < 0) {
                fail("Invalid weight at edge " + i);
            }

            byte flags = graph.roadFlags[i];
            if ((flags & ~RoadGraph.FLAG_HIGHWAY) != 0) {
                fail("Unexpected road flags at edge " + i);
            }

            if ((flags & RoadGraph.FLAG_HIGHWAY) != 0) {
                highwayEdges++;
            }
        }

        assertTrue(highwayEdges > 0, "No highway-flagged edges found");
        assertTrue(highwayEdges < graph.edgeCount, "Every edge is flagged");

        System.out.printf(
                "Graph: %,d nodes, %,d edges, %,d highway-flagged edges%n",
                graph.nodeCount, graph.edgeCount, highwayEdges);

        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);

        printSnap(graph, index, "Indiranagar reference",
                12.9782941, 77.6386519);

        // Airport-area reference, not a verified terminal entrance.
        printSnap(graph, index, "Airport-area reference",
                13.1989, 77.7056);
    }

    private void printSnap(
            RoadGraph graph,
            LatitudeSnapIndex index,
            String label,
            double lat,
            double lng) {

        int node = index.nearestNode(lat, lng).orElseThrow();

        double distance = GraphLoader.haversineMeters(
                lat, lng, graph.lat[node], graph.lng[node]);

        System.out.printf(
                "%s: node=%d, nearest=(%.7f, %.7f), snap=%.2f m%n",
                label, node, graph.lat[node], graph.lng[node], distance);
    }
}