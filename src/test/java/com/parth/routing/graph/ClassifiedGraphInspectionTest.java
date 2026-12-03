package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("integration")
class ClassifiedGraphInspectionTest {

    @Test
    void inspectsClassifiedBangaloreGraph() throws Exception {
        Path file = Path.of("data/bangalore-classified.bin");
        assumeTrue(Files.isRegularFile(file),
                "Separate classified graph has not been built");

        RoadGraph graph = GraphLoader.loadBinary(file);

        assertTrue(graph.nodeCount > 0);
        assertTrue(graph.edgeCount > 0);
        assertTrue(graph.hasRoadFlags(), "Road flags should be present");

        int highwayEdges = 0;
        for (int edge = 0; edge < graph.edgeCount; edge++) {
            if (graph.isHighway(edge)) {
                highwayEdges++;
            }
        }

        System.out.printf(
                "Classified graph: %,d nodes, %,d edges, %,d highway-flagged edges%n",
                graph.nodeCount, graph.edgeCount, highwayEdges
        );
    }
}