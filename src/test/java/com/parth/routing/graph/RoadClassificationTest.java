package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoadClassificationTest {

    @TempDir
    Path tempDir;

    private RoadGraph loadWay(String tags) throws Exception {
        String json = """
                {
                  "elements": [{
                    "type": "way",
                    "nodes": [1, 2],
                    "geometry": [
                      {"lat": 12.97, "lon": 77.60},
                      {"lat": 12.98, "lon": 77.60}
                    ],
                    "tags": %s
                  }]
                }
                """.formatted(tags);

        Path file = tempDir.resolve("way.json");
        Files.writeString(file, json);
        return GraphLoader.load(file);
    }

    @Test
    void flagsHighwayTypes() throws Exception {
        for (String type : List.of(
                "motorway", "motorway_link", "trunk", "trunk_link", "motorroad")) {

            RoadGraph graph = loadWay(
                    """
                    {"highway": "%s", "oneway": "yes"}
                    """.formatted(type));

            assertTrue(graph.hasRoadFlags());
            assertEquals(1, graph.edgeCount, type);
            assertTrue(graph.isHighway(0), type);
        }
    }

    @Test
    void leavesOrdinaryPrimaryRoadUnflagged() throws Exception {
        RoadGraph graph = loadWay("""
                {"highway": "primary", "oneway": "yes"}
                """);

        assertTrue(graph.hasRoadFlags());
        assertFalse(graph.isHighway(0));
    }

    @Test
    void flagsMotorroadTagAndPreservesReverseDirection() throws Exception {
        RoadGraph graph = loadWay("""
                {"highway": "primary", "motorroad": "yes", "oneway": "-1"}
                """);

        assertEquals(1, graph.edgeCount);
        assertTrue(graph.isHighway(0));
        // Original node 1 maps to index 0; node 2 maps to index 1.
        assertArrayEquals(new int[]{0, 0, 1}, graph.head);
        assertArrayEquals(new int[]{0}, graph.to);
    }

    @Test
    void reverseGraphPreservesEachEdgesFlag() {
        RoadGraph graph = new RoadGraph(
                3, 2,
                new int[]{0, 2, 2, 2},
                new int[]{1, 2},
                new float[]{100, 200},
                new float[]{10, 20},
                new double[]{0, 0, 0},
                new double[]{0, 0, 0},
                new byte[]{RoadGraph.FLAG_HIGHWAY, 0}
        );

        RoadGraph reverse = ReverseGraph.build(graph);

        assertTrue(reverse.hasRoadFlags());
        assertArrayEquals(new int[]{0, 0, 1, 2}, reverse.head);
        assertArrayEquals(new int[]{0, 0}, reverse.to);
        assertTrue(reverse.isHighway(0));
        assertFalse(reverse.isHighway(1));
    }

    @Test
    void reverseOfLegacyGraphStillHasUnknownFlags() {
        RoadGraph legacy = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{100},
                new float[]{10},
                new double[]{0, 0},
                new double[]{0, 0}
        );

        assertFalse(ReverseGraph.build(legacy).hasRoadFlags());
    }
}