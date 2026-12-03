package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class FindHighwayDetour {

    public static void main(String[] args) throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-classified.bin"));

        if (!graph.hasRoadFlags()) {
            throw new IllegalStateException("Graph has no road flags");
        }

        // Choose starts with an allowed outgoing edge and destinations
        // with an allowed incoming edge.
        boolean[] canStart = new boolean[graph.nodeCount];
        boolean[] canEnd = new boolean[graph.nodeCount];

        for (int u = 0; u < graph.nodeCount; u++) {
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                if (!graph.isHighway(edge)) {
                    canStart[u] = true;
                    canEnd[graph.to[edge]] = true;
                }
            }
        }

        List<Integer> starts = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();

        for (int node = 0; node < graph.nodeCount; node++) {
            if (canStart[node]) starts.add(node);
            if (canEnd[node]) ends.add(node);
        }

        if (starts.isEmpty() || ends.isEmpty()) {
            System.out.println("No suitable non-highway endpoints found.");
            return;
        }

        Random random = new Random(20261203L);
        int attempts = 40;

        for (int i = 0; i < attempts; i++) {
            int start = starts.get(random.nextInt(starts.size()));
            int end = ends.get(random.nextInt(ends.size()));

            if (start == end) continue;

            System.out.printf("Checking pair %d of %d...%n", i + 1, attempts);

            var normal = Dijkstra.shortestPath(graph, start, end, false);
            if (normal.isEmpty()) continue;

            var avoided = Dijkstra.shortestPath(graph, start, end, true);
            if (avoided.isEmpty()) continue;

            double normalMeters = normal.get().distanceMeters();
            double avoidedMeters = avoided.get().distanceMeters();

            if (avoidedMeters > normalMeters + 1.0) {
                System.out.println("\n--- Detour example ---");

                System.out.printf(Locale.ROOT,
                        "Start: %.15f, %.15f%n",
                        graph.lat[start], graph.lng[start]);

                System.out.printf(Locale.ROOT,
                        "End:   %.15f, %.15f%n",
                        graph.lat[end], graph.lng[end]);

                System.out.printf(Locale.ROOT,
                        "Normal: %.2f meters%n", normalMeters);

                System.out.printf(Locale.ROOT,
                        "Avoiding highways: %.2f meters%n", avoidedMeters);

                return;
            }
        }

        System.out.println(
                "No reachable detour found in these 40 pairs. "
                        + "We can expand the search.");
    }
}