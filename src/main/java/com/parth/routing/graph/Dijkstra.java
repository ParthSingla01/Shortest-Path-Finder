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

    // An entry in the priority queue: a node and its best-known distance
    // at the time this entry was added.
    private record QueueEntry(int node, double distance) {}

    public static Optional<Result> shortestPath(
            RoadGraph graph, int start, int destination) {

        if (start < 0 || start >= graph.nodeCount
                || destination < 0 || destination >= graph.nodeCount) {
            throw new IllegalArgumentException("Invalid graph node index");
        }

        double[] distance = new double[graph.nodeCount];
        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        distance[start] = 0.0;

        // previous[v] stores the node immediately before v on the best path.
        int[] previous = new int[graph.nodeCount];
        Arrays.fill(previous, -1);

        PriorityQueue<QueueEntry> queue = new PriorityQueue<>(
                Comparator.comparingDouble(QueueEntry::distance)
        );
        queue.add(new QueueEntry(start, 0.0));

        while (!queue.isEmpty()) {
            QueueEntry current = queue.poll();
            int u = current.node();

            // Ignore an old queue entry if a shorter path was found later.
            if (current.distance() > distance[u]) {
                continue;
            }

            // The shortest distance to this node is now final.
            if (u == destination) {
                break;
            }

            // In CSR, outgoing edges of u are in [head[u], head[u + 1]).
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                int v = graph.to[edge];
                double candidate = distance[u] + graph.dist[edge];

                if (candidate < distance[v]) {
                    distance[v] = candidate;
                    previous[v] = u;
                    queue.add(new QueueEntry(v, candidate));
                }
            }
        }

        if (Double.isInfinite(distance[destination])) {
            return Optional.empty();
        }

        // Reconstruct the path backwards, then reverse it.
        List<Integer> path = new ArrayList<>();
        for (int node = destination; node != -1; node = previous[node]) {
            path.add(node);
        }
        Collections.reverse(path);

        return Optional.of(new Result(
                distance[destination],
                List.copyOf(path)
        ));
    }
}