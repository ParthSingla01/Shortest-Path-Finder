package com.parth.routing.graph;

import java.util.Arrays;

public class ReverseGraph {

    public static RoadGraph build(RoadGraph graph) {
        int n = graph.nodeCount;
        int m = graph.edgeCount;

        // Count incoming edges for each node.
        int[] head = new int[n + 1];
        for (int edge = 0; edge < m; edge++) {
            head[graph.to[edge] + 1]++;
        }

        // Convert counts into CSR offsets.
        for (int node = 0; node < n; node++) {
            head[node + 1] += head[node];
        }

        int[] to = new int[m];
        float[] dist = new float[m];
        float[] time = new float[m];
        byte[] roadFlags = graph.hasRoadFlags() ? new byte[m] : null;
        int[] fill = Arrays.copyOf(head, n);

        // Original u -> v becomes v -> u with the same weights.
        for (int u = 0; u < n; u++) {
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                int v = graph.to[edge];
                int slot = fill[v]++;

                to[slot] = u;
                dist[slot] = graph.dist[edge];
                time[slot] = graph.time[edge];
                if (roadFlags != null) {
                    roadFlags[slot] = graph.roadFlags[edge];
                }
            }
        }

        // Coordinates don't change when edges are reversed.
        return new RoadGraph(
                n, m, head, to, dist, time, graph.lat, graph.lng, roadFlags);
    }
}