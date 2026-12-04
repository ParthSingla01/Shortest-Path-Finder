package com.parth.routing.graph;

import java.util.Locale;
import java.util.Objects;

public final class RouteCacheKey {

    private RouteCacheKey() {}

    public static String of(
            String graphFingerprint,
            int start,
            int end,
            String algorithm,
            String mode,
            boolean avoidHighways) {

        Objects.requireNonNull(graphFingerprint, "graphFingerprint");
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(mode, "mode");

        if (!graphFingerprint.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid graph fingerprint");
        }
        if (start < 0 || end < 0) {
            throw new IllegalArgumentException("Invalid node index");
        }

        String normalizedAlgorithm = algorithm.toLowerCase(Locale.ROOT);
        String normalizedMode = mode.toLowerCase(Locale.ROOT);

        if (!normalizedAlgorithm.equals("dijkstra")
                && !normalizedAlgorithm.equals("astar")
                && !normalizedAlgorithm.equals("bidirectional")) {
            throw new IllegalArgumentException("Unknown algorithm");
        }

        if (!normalizedMode.equals("distance")
                && !normalizedMode.equals("time")) {
            throw new IllegalArgumentException("Unknown mode");
        }

        // Bump v1 if cached-route representation or routing semantics change.
        return "route:v1:"
                + graphFingerprint + ":"
                + normalizedAlgorithm + ":"
                + normalizedMode + ":"
                + (avoidHighways ? "1" : "0") + ":"
                + start + ":"
                + end;
    }
}