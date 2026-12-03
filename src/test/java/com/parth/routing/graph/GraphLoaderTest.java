package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@org.junit.jupiter.api.Tag("integration")
class GraphLoaderTest {

    @Test
    void loadsBangaloreGraph(
            @org.junit.jupiter.api.io.TempDir Path tempDir) throws Exception {
        Path json = Path.of("data/bangalore.json");
        org.junit.jupiter.api.Assumptions.assumeTrue(
                Files.exists(json),
                "data/bangalore.json is missing"
        );

        RoadGraph g = GraphLoader.load(json);
        System.out.printf("Nodes: %,d  Edges: %,d%n", g.nodeCount, g.edgeCount);
        assertTrue(g.nodeCount > 10_000, "expected tens of thousands of nodes, got " + g.nodeCount);
        assertTrue(g.edgeCount > g.nodeCount, "edges should exceed nodes");

        // Round-trip through the binary format (used for fast startup in Phase 2)
        Path bin = tempDir.resolve("bangalore-graph.bin");
        GraphLoader.save(g, bin);
        RoadGraph g2 = GraphLoader.loadBinary(bin);
        assertEquals(g.nodeCount, g2.nodeCount);
        assertEquals(g.edgeCount, g2.edgeCount);
        System.out.println("Binary round-trip OK: " + (Files.size(bin) / 1024) + " KB");
    }

    @Test
    void findsRouteAlongRealRoadEdge() throws Exception {
        Path json = Path.of("data/bangalore.json");
        assertTrue(Files.exists(json), "Download data/bangalore.json first");

        RoadGraph graph = GraphLoader.load(json);

        // Find a node with at least one outgoing edge.
        int start = -1;
        for (int i = 0; i < graph.nodeCount; i++) {
            if (graph.head[i] < graph.head[i + 1]) {
                start = i;
                break;
            }
        }
        assertTrue(start >= 0, "Expected at least one road edge");

        int destination = graph.to[graph.head[start]];
        Dijkstra.Result result = Dijkstra.shortestPath(graph, start, destination)
                .orElseThrow();

        assertEquals(start, result.path().get(0));
        assertEquals(destination, result.path().get(result.path().size() - 1));
        assertTrue(result.distanceMeters() >= 0);

        System.out.printf("Real-graph route: %d -> %d, %.2f meters%n",
                start, destination, result.distanceMeters());
    }
}
