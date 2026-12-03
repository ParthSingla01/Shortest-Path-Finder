package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FindHighwayExample {

    private record Candidate(int start, int end) {}

    public static void main(String[] args) throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-classified.bin"));

        if (!graph.hasRoadFlags()) {
            throw new IllegalStateException("Graph has no road flags");
        }

        List<Candidate> candidates = new ArrayList<>();

        for (int u = 0; u < graph.nodeCount; u++) {
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                int v = graph.to[edge];

                if (graph.isHighway(edge)
                        && u != v
                        && graph.dist[edge] > 0.01f) {
                    candidates.add(new Candidate(u, v));
                }
            }
        }

        if (candidates.isEmpty()) {
            System.out.println("No highway edges found.");
            return;
        }

        int attempts = Math.min(25, candidates.size());
        Candidate noRouteCandidate = null;
        double noRouteNormalDistance = 0;

        for (int i = 0; i < attempts; i++) {
            Candidate candidate = candidates.get(
                    (int) ((long) i * candidates.size() / attempts));

            int start = candidate.start();
            int end = candidate.end();

            // Identical coordinates would snap to the same location.
            if (graph.lat[start] == graph.lat[end]
                    && graph.lng[start] == graph.lng[end]) {
                continue;
            }

            System.out.printf("Checking example %d of %d...%n", i + 1, attempts);

            var normal = Dijkstra.shortestPath(graph, start, end, false);
            var avoided = Dijkstra.shortestPath(graph, start, end, true);

            if (normal.isEmpty()) {
                continue;
            }

            if (avoided.isPresent()
                    && avoided.get().distanceMeters()
                    > normal.get().distanceMeters() + 0.01) {

                printExample(graph, candidate, normal.get().distanceMeters());
                System.out.printf(Locale.ROOT,
                        "Avoiding highways: %.2f meters%n",
                        avoided.get().distanceMeters());
                return;
            }

            if (avoided.isEmpty() && noRouteCandidate == null) {
                noRouteCandidate = candidate;
                noRouteNormalDistance = normal.get().distanceMeters();
            }
        }

        if (noRouteCandidate != null) {
            System.out.println("No longer alternative found in this sample.");
            printExample(graph, noRouteCandidate, noRouteNormalDistance);
            System.out.println("Avoiding highways: no route found.");
        } else {
            System.out.println(
                    "No different example found in this sample. "
                            + "We can try a broader search.");
        }
    }

    private static void printExample(
            RoadGraph graph, Candidate candidate, double normalDistance) {

        int start = candidate.start();
        int end = candidate.end();

        System.out.println("\n--- Example ---");
        System.out.printf(Locale.ROOT,
                "Start: %.15f, %.15f%n", graph.lat[start], graph.lng[start]);
        System.out.printf(Locale.ROOT,
                "End:   %.15f, %.15f%n", graph.lat[end], graph.lng[end]);
        System.out.printf(Locale.ROOT,
                "Normal route: %.2f meters%n", normalDistance);
    }
}