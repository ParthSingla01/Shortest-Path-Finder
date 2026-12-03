package com.parth.routing.graph;

public class TimeHeuristic {

    /**
     * Finds a conservative seconds-per-meter factor from the graph.
     * Returns zero when no useful positive-length edge is available.
     */
    public static double scaleFor(RoadGraph graph) {
        double minimum = Double.POSITIVE_INFINITY;

        for (int u = 0; u < graph.nodeCount; u++) {
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                int v = graph.to[edge];
                float seconds = graph.time[edge];

                double meters = GraphLoader.haversineMeters(
                        graph.lat[u], graph.lng[u],
                        graph.lat[v], graph.lng[v]);

                if (!Float.isFinite(seconds) || seconds < 0
                        || !Double.isFinite(meters)) {
                    throw new IllegalArgumentException(
                            "Graph contains an invalid time or coordinate");
                }

                if (meters > 0) {
                    minimum = Math.min(minimum, seconds / meters);
                }
            }
        }

        if (Double.isInfinite(minimum)) {
            return 0.0;
        }

        // Leave a margin for floating-point rounding.
        return minimum * 0.999;
    }
}