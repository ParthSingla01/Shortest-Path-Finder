package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PbfConverterGraphLoaderTest {

    @TempDir
    Path tempDir;

    private RoadGraph loadFixture() throws Exception {
        Path json = tempDir.resolve("converter-output.json");

        try (InputStream input = getClass().getResourceAsStream(
                "/fixtures/pbf-converter-output.json")) {
            assertNotNull(input, "Converter fixture is missing");
            Files.copy(input, json);
        }

        return GraphLoader.load(json);
    }

    @Test
    void loadsDirectionsAndHighwayFlagsFromConverterOutput()
            throws Exception {
        RoadGraph graph = loadFixture();

        assertEquals(3, graph.nodeCount);
        assertEquals(3, graph.edgeCount);
        assertTrue(graph.hasRoadFlags());

        // Node indices correspond to fixture node IDs 1, 2, and 3.
        // Way 10 is reversed: 2 -> 1 and is flagged as a highway.
        // Way 11 is residential and bidirectional: 2 <-> 3.
        assertArrayEquals(new int[]{0, 0, 2, 3}, graph.head);
        assertArrayEquals(new int[]{0, 2, 1}, graph.to);
        assertArrayEquals(
                new byte[]{RoadGraph.FLAG_HIGHWAY, 0, 0},
                graph.roadFlags
        );

        assertTrue(Dijkstra.shortestPath(graph, 2, 0, false).isPresent());
        assertTrue(Dijkstra.shortestPath(graph, 0, 2, false).isEmpty());

        // Avoidance blocks the flagged edge but keeps the residential edge.
        assertTrue(Dijkstra.shortestPath(graph, 2, 0, true).isEmpty());
        assertTrue(Dijkstra.shortestPath(graph, 2, 1, true).isPresent());
    }

    @Test
    void converterGraphSurvivesBinaryRoundTrip() throws Exception {
        RoadGraph original = loadFixture();
        Path binary = tempDir.resolve("fixture-graph.bin");

        GraphLoader.save(original, binary);
        RoadGraph loaded = GraphLoader.loadBinary(binary);

        assertEquals(original.nodeCount, loaded.nodeCount);
        assertEquals(original.edgeCount, loaded.edgeCount);
        assertTrue(loaded.hasRoadFlags());
        assertArrayEquals(original.head, loaded.head);
        assertArrayEquals(original.to, loaded.to);
        assertArrayEquals(original.roadFlags, loaded.roadFlags);
        assertArrayEquals(original.lat, loaded.lat);
        assertArrayEquals(original.lng, loaded.lng);
    }
}