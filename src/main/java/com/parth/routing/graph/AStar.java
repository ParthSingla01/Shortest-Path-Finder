package com.parth.routing.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

public class AStar {

    private record QueueEntry(int node, double distance, double priority) {}
    private record SearchResult(double cost, List<Integer> path) {}

    public static Optional<Dijkstra.Result> shortestPath(
            RoadGraph graph, int start, int destination) {

        return shortestPath(graph, start, destination, false);
    }

    public static Optional<Dijkstra.Result> shortestPath(
            RoadGraph graph, int start, int destination, boolean avoidHighways) {

        return search(graph, start, destination, graph.dist, 1.0, avoidHighways)
                .map(result -> new Dijkstra.Result(result.cost(), result.path()));
    }

    public static Optional<Dijkstra.TimeResult> shortestTravelTime(
            RoadGraph graph, int start, int destination) {

        return shortestTravelTime(graph, start, destination, false);
    }

    public static Optional<Dijkstra.TimeResult> shortestTravelTime(
            RoadGraph graph, int start, int destination, boolean avoidHighways) {

        return search(
                graph, start, destination, graph.time,
                timeScaleFor(graph), avoidHighways)
                .map(result -> new Dijkstra.TimeResult(result.cost(), result.path()));
    }

    private static Optional<SearchResult> search(
            RoadGraph graph, int start, int destination,
            float[] weights, double heuristicMultiplier,
            boolean avoidHighways) {

        if (start < 0 || start >= graph.nodeCount
                || destination < 0 || destination >= graph.nodeCount) {
            throw new IllegalArgumentException("Invalid graph node index");
        }

        if (avoidHighways && !graph.hasRoadFlags()) {
            throw new IllegalStateException(
                    "Cannot avoid highways: road classifications are unavailable");
        }

        double[] distance = new double[graph.nodeCount];
        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        distance[start] = 0.0;

        int[] previous = new int[graph.nodeCount];
        Arrays.fill(previous, -1);

        PriorityQueue<QueueEntry> queue = new PriorityQueue<>(
                Comparator.comparingDouble(QueueEntry::priority)
        );

        double initialHeuristic =
                heuristic(graph, start, destination) * heuristicMultiplier;
        queue.add(new QueueEntry(start, 0.0, initialHeuristic));

        while (!queue.isEmpty()) {
            QueueEntry current = queue.poll();
            int u = current.node();

            // Ignore an entry superseded by a shorter path.
            if (current.distance() > distance[u]) {
                continue;
            }

            if (u == destination) {
                break;
            }

            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                if (avoidHighways && graph.isHighway(edge)) {
                    continue;
                }
                int v = graph.to[edge];
                double candidate = distance[u] + weights[edge];

                if (candidate < distance[v]) {
                    distance[v] = candidate;
                    previous[v] = u;

                    double estimate = heuristic(graph, v, destination) * heuristicMultiplier;
                    double priority = candidate + estimate;
                    queue.add(new QueueEntry(v, candidate, priority));
                }
            }
        }

        if (Double.isInfinite(distance[destination])) {
            return Optional.empty();
        }

        List<Integer> path = new ArrayList<>();
        for (int node = destination; node != -1; node = previous[node]) {
            path.add(node);
        }
        Collections.reverse(path);

        return Optional.of(new SearchResult(
                distance[destination],
                List.copyOf(path)
        ));
    }

    private static double heuristic(RoadGraph graph, int node, int destination) {
        double straightLineMeters = GraphLoader.haversineMeters(
                graph.lat[node], graph.lng[node],
                graph.lat[destination], graph.lng[destination]);

        // Small safety margin for float edge-distance rounding.
        return straightLineMeters * 0.999;
    }

    private record CachedTimeScale(RoadGraph graph, double scale) {}

    private static volatile CachedTimeScale cachedTimeScale;

    private static double timeScaleFor(RoadGraph graph) {
        CachedTimeScale cached = cachedTimeScale;

        if (cached != null && cached.graph() == graph) {
            return cached.scale();
        }

        synchronized (AStar.class) {
            cached = cachedTimeScale;

            if (cached == null || cached.graph() != graph) {
                cached = new CachedTimeScale(graph, TimeHeuristic.scaleFor(graph));
                cachedTimeScale = cached;
            }

            return cached.scale();
        }
    }
}