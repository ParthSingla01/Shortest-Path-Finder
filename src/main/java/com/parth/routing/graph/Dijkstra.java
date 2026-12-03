package com.parth.routing.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

public class Dijkstra {

    public record Result(double distanceMeters, List<Integer> path) {}

    public record TimeResult(double timeSeconds, List<Integer> path) {}

    private record QueueEntry(int node, double cost) {}

    private record ComputedRoute(double cost, List<Integer> path) {}

    public static Optional<Result> shortestPath(
            RoadGraph graph, int start, int destination) {

        return shortestPath(graph, start, destination, false);
    }

    public static Optional<Result> shortestPath(
            RoadGraph graph, int start, int destination, boolean avoidHighways) {

        return compute(graph, start, destination, graph.dist, avoidHighways)
                .map(result -> new Result(result.cost(), result.path()));
    }

    public static Optional<TimeResult> shortestTravelTime(
            RoadGraph graph, int start, int destination) {

        return shortestTravelTime(graph, start, destination, false);
    }

    public static Optional<TimeResult> shortestTravelTime(
            RoadGraph graph, int start, int destination, boolean avoidHighways) {

        return compute(graph, start, destination, graph.time, avoidHighways)
                .map(result -> new TimeResult(result.cost(), result.path()));
    }

    private static Optional<ComputedRoute> compute(
            RoadGraph graph, int start, int destination,
            float[] weights, boolean avoidHighways) {

        if (start < 0 || start >= graph.nodeCount
                || destination < 0 || destination >= graph.nodeCount) {
            throw new IllegalArgumentException("Invalid graph node index");
        }

        if (avoidHighways && !graph.hasRoadFlags()) {
            throw new IllegalStateException(
                    "Cannot avoid highways: road classifications are unavailable");
        }

        double[] cost = new double[graph.nodeCount];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        cost[start] = 0.0;

        int[] previous = new int[graph.nodeCount];
        Arrays.fill(previous, -1);

        PriorityQueue<QueueEntry> queue = new PriorityQueue<>(
                Comparator.comparingDouble(QueueEntry::cost)
        );
        queue.add(new QueueEntry(start, 0.0));

        while (!queue.isEmpty()) {
            QueueEntry current = queue.poll();
            int u = current.node();

            if (current.cost() > cost[u]) {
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
                double candidate = cost[u] + weights[edge];

                if (candidate < cost[v]) {
                    cost[v] = candidate;
                    previous[v] = u;
                    queue.add(new QueueEntry(v, candidate));
                }
            }
        }

        if (Double.isInfinite(cost[destination])) {
            return Optional.empty();
        }

        List<Integer> path = new ArrayList<>();
        for (int node = destination; node != -1; node = previous[node]) {
            path.add(node);
        }
        Collections.reverse(path);

        return Optional.of(new ComputedRoute(cost[destination], List.copyOf(path)));
    }
}