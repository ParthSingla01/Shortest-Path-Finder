package com.parth.routing.graph;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

public class BidirectionalDijkstra {

    private record QueueEntry(int node, double distance) {}
    private record SearchResult(double cost, List<Integer> path) {}

    /**
     * reverse must be the reversed graph built from graph.
     * Both graphs must use the same node indices.
     */
    public static Optional<Dijkstra.Result> shortestPath(
            RoadGraph graph, RoadGraph reverse, int start, int destination) {

        return shortestPath(graph, reverse, start, destination, false);
    }

    public static Optional<Dijkstra.Result> shortestPath(
            RoadGraph graph, RoadGraph reverse, int start, int destination,
            boolean avoidHighways) {

        return search(
                graph, reverse, start, destination,
                graph.dist, reverse.dist, avoidHighways)
                .map(result -> new Dijkstra.Result(result.cost(), result.path()));
    }

    public static Optional<Dijkstra.TimeResult> shortestTravelTime(
            RoadGraph graph, RoadGraph reverse, int start, int destination) {

        return shortestTravelTime(graph, reverse, start, destination, false);
    }

    public static Optional<Dijkstra.TimeResult> shortestTravelTime(
            RoadGraph graph, RoadGraph reverse, int start, int destination,
            boolean avoidHighways) {

        return search(
                graph, reverse, start, destination,
                graph.time, reverse.time, avoidHighways)
                .map(result -> new Dijkstra.TimeResult(result.cost(), result.path()));
    }

    private static Optional<SearchResult> search(
            RoadGraph graph, RoadGraph reverse, int start, int destination,
            float[] forwardWeights, float[] backwardWeights,
            boolean avoidHighways) {

        int n = graph.nodeCount;

        if (reverse.nodeCount != n || reverse.edgeCount != graph.edgeCount) {
            throw new IllegalArgumentException("Graph dimensions do not match");
        }
        if (start < 0 || start >= n || destination < 0 || destination >= n) {
            throw new IllegalArgumentException("Invalid graph node index");
        }

        if (avoidHighways && (!graph.hasRoadFlags() || !reverse.hasRoadFlags())) {
            throw new IllegalStateException(
                    "Cannot avoid highways: road classifications are unavailable");
        }

        double[] forwardDist = new double[n];
        double[] backwardDist = new double[n];
        Arrays.fill(forwardDist, Double.POSITIVE_INFINITY);
        Arrays.fill(backwardDist, Double.POSITIVE_INFINITY);
        forwardDist[start] = 0;
        backwardDist[destination] = 0;

        int[] previous = new int[n];
        int[] next = new int[n];
        Arrays.fill(previous, -1);
        Arrays.fill(next, -1);

        Comparator<QueueEntry> byDistance =
                Comparator.comparingDouble(QueueEntry::distance);

        PriorityQueue<QueueEntry> forwardQueue = new PriorityQueue<>(byDistance);
        PriorityQueue<QueueEntry> backwardQueue = new PriorityQueue<>(byDistance);
        forwardQueue.add(new QueueEntry(start, 0));
        backwardQueue.add(new QueueEntry(destination, 0));

        double best = start == destination ? 0 : Double.POSITIVE_INFINITY;
        int meetingNode = start == destination ? start : -1;

        while (true) {
            double forwardMin = peekDistance(forwardQueue, forwardDist);
            double backwardMin = peekDistance(backwardQueue, backwardDist);

            if (Double.isInfinite(forwardMin) || Double.isInfinite(backwardMin)) {
                break;
            }

            // No unexplored combination can improve the best route found.
            if (forwardMin + backwardMin >= best) {
                break;
            }

            if (forwardMin <= backwardMin) {
                QueueEntry entry = forwardQueue.poll();
                if (entry == null) {
                    throw new IllegalStateException("Forward queue unexpectedly empty");
                }
                int u = entry.node();

                for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                    if (avoidHighways && graph.isHighway(edge)) {
                        continue;
                    }
                    int v = graph.to[edge];
                    double candidate = forwardDist[u] + forwardWeights[edge];

                    if (candidate < forwardDist[v]) {
                        forwardDist[v] = candidate;
                        previous[v] = u;
                        forwardQueue.add(new QueueEntry(v, candidate));

                        double completeDistance = candidate + backwardDist[v];
                        if (completeDistance < best) {
                            best = completeDistance;
                            meetingNode = v;
                        }
                    }
                }
            } else {
                QueueEntry entry = backwardQueue.poll();
                if (entry == null) {
                    throw new IllegalStateException("Backward queue unexpectedly empty");
                }
                int u = entry.node();

                // u -> v in the reversed graph means v -> u in the original.
                for (int edge = reverse.head[u]; edge < reverse.head[u + 1]; edge++) {
                    if (avoidHighways && reverse.isHighway(edge)) {
                        continue;
                    }
                    int v = reverse.to[edge];
                    double candidate = backwardDist[u] + backwardWeights[edge];

                    if (candidate < backwardDist[v]) {
                        backwardDist[v] = candidate;
                        next[v] = u;
                        backwardQueue.add(new QueueEntry(v, candidate));

                        double completeDistance = candidate + forwardDist[v];
                        if (completeDistance < best) {
                            best = completeDistance;
                            meetingNode = v;
                        }
                    }
                }
            }
        }

        if (meetingNode == -1) {
            return Optional.empty();
        }

        List<Integer> path = new ArrayList<>();

        // Start -> meeting node.
        for (int node = meetingNode; node != -1; node = previous[node]) {
            path.add(node);
        }
        Collections.reverse(path);

        // Meeting node -> destination; don't add the meeting node twice.
        for (int node = next[meetingNode]; node != -1; node = next[node]) {
            path.add(node);
        }

        return Optional.of(new SearchResult(best, List.copyOf(path)));
    }

    private static double peekDistance(
            PriorityQueue<QueueEntry> queue, double[] bestDistance) {

        while (!queue.isEmpty()
                && queue.peek().distance() > bestDistance[queue.peek().node()]) {
            queue.poll();
        }

        return queue.isEmpty()
                ? Double.POSITIVE_INFINITY
                : queue.peek().distance();
    }
}