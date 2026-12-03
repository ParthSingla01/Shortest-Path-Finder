package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphLoaderTest {

    @Test
    void loadsBangaloreGraph() throws Exception {
        Path json = Path.of("data/bangalore.json");
        if (!Files.exists(json)) {
            System.out.println("SKIP: data/bangalore.json not found. Download it first (Phase 1, Step 1).");
            return;
        }

        RoadGraph g = GraphLoader.load(json);
        System.out.printf("Nodes: %,d  Edges: %,d%n", g.nodeCount, g.edgeCount);
        assertTrue(g.nodeCount > 10_000, "expected tens of thousands of nodes, got " + g.nodeCount);
        assertTrue(g.edgeCount > g.nodeCount, "edges should exceed nodes");

        // Round-trip through the binary format (used for fast startup in Phase 2)
        Path bin = Path.of("data/bangalore-graph.bin");
        GraphLoader.save(g, bin);
        RoadGraph g2 = GraphLoader.loadBinary(bin);
        assertEquals(g.nodeCount, g2.nodeCount);
        assertEquals(g.edgeCount, g2.edgeCount);
        System.out.println("Binary round-trip OK: " + (Files.size(bin) / 1024) + " KB");
    }
}
