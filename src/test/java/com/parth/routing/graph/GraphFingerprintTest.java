package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GraphFingerprintTest {

    private RoadGraph graph(float distance, double latitude, byte[] flags) {
        return new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{distance},
                new float[]{10},
                new double[]{latitude, 12.98},
                new double[]{77.60, 77.61},
                flags
        );
    }

    @Test
    void sameGraphContentsProduceSameFingerprint() {
        RoadGraph first = graph(100, 12.97, new byte[]{0});
        RoadGraph second = graph(100, 12.97, new byte[]{0});

        assertEquals(
                GraphFingerprint.sha256(first),
                GraphFingerprint.sha256(second));
        assertEquals(64, GraphFingerprint.sha256(first).length());
    }

    @Test
    void changedWeightChangesFingerprint() {
        assertNotEquals(
                GraphFingerprint.sha256(graph(100, 12.97, new byte[]{0})),
                GraphFingerprint.sha256(graph(101, 12.97, new byte[]{0})));
    }

    @Test
    void changedCoordinatesChangeFingerprint() {
        assertNotEquals(
                GraphFingerprint.sha256(graph(100, 12.97, new byte[]{0})),
                GraphFingerprint.sha256(graph(100, 12.96, new byte[]{0})));
    }

    @Test
    void changedFlagsChangeFingerprint() {
        assertNotEquals(
                GraphFingerprint.sha256(graph(100, 12.97, new byte[]{0})),
                GraphFingerprint.sha256(
                        graph(100, 12.97, new byte[]{RoadGraph.FLAG_HIGHWAY})));
    }

    @Test
    void unknownFlagsDifferFromKnownUnflaggedRoad() {
        assertNotEquals(
                GraphFingerprint.sha256(graph(100, 12.97, null)),
                GraphFingerprint.sha256(graph(100, 12.97, new byte[]{0})));
    }
}