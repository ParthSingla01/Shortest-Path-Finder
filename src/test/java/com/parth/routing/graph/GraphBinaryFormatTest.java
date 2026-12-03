package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class GraphBinaryFormatTest {

    @TempDir
    Path tempDir;

    private RoadGraph graph(byte[] flags) {
        return new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{100},
                new float[]{10},
                new double[]{12.97, 12.98},
                new double[]{77.60, 77.61},
                flags
        );
    }

    @Test
    void roundTripsGraphWithFlags() throws Exception {
        RoadGraph original = graph(new byte[]{RoadGraph.FLAG_HIGHWAY});
        Path file = tempDir.resolve("classified.bin");

        GraphLoader.save(original, file);
        RoadGraph loaded = GraphLoader.loadBinary(file);

        assertTrue(loaded.hasRoadFlags());
        assertTrue(loaded.isHighway(0));
        assertArrayEquals(original.head, loaded.head);
        assertArrayEquals(original.to, loaded.to);
        assertArrayEquals(original.dist, loaded.dist, 0.0f);
        assertArrayEquals(original.time, loaded.time, 0.0f);
        assertArrayEquals(original.lat, loaded.lat, 0.0);
        assertArrayEquals(original.lng, loaded.lng, 0.0);
    }

    @Test
    void roundTripsGraphWithUnknownFlags() throws Exception {
        Path file = tempDir.resolve("unknown.bin");

        GraphLoader.save(graph(null), file);
        RoadGraph loaded = GraphLoader.loadBinary(file);

        assertFalse(loaded.hasRoadFlags());
        assertThrows(IllegalStateException.class, () -> loaded.isHighway(0));
    }

    @Test
    void readsLegacyBinaryWithoutClaimingItHasFlags() throws Exception {
        Path file = tempDir.resolve("legacy.bin");

        try (DataOutputStream out =
                     new DataOutputStream(Files.newOutputStream(file))) {
            out.writeInt(2); // nodes
            out.writeInt(1); // edges

            for (int value : new int[]{0, 1, 1}) out.writeInt(value);
            out.writeInt(1);       // to
            out.writeFloat(100);   // distance
            out.writeFloat(10);    // time
            out.writeDouble(12.97);
            out.writeDouble(12.98);
            out.writeDouble(77.60);
            out.writeDouble(77.61);
        }

        RoadGraph loaded = GraphLoader.loadBinary(file);

        assertEquals(2, loaded.nodeCount);
        assertEquals(1, loaded.edgeCount);
        assertArrayEquals(new int[]{0, 1, 1}, loaded.head);
        assertArrayEquals(new int[]{1}, loaded.to);
        assertFalse(loaded.hasRoadFlags());
    }

    @Test
    void rejectsTruncatedBinary() throws Exception {
        Path file = tempDir.resolve("truncated.bin");
        GraphLoader.save(graph(new byte[]{RoadGraph.FLAG_HIGHWAY}), file);

        byte[] bytes = Files.readAllBytes(file);
        Files.write(file, Arrays.copyOf(bytes, bytes.length - 1));

        assertThrows(IOException.class, () -> GraphLoader.loadBinary(file));
    }
}