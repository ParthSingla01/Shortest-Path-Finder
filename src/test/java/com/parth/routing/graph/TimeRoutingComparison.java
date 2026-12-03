package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public class TimeRoutingComparison {

    public static void main(String[] args) throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-graph.bin"));
        RoadGraph reverse = ReverseGraph.build(graph);

        if (graph.nodeCount == 0) {
            throw new IllegalStateException("Graph is empty");
        }

        int pairs = 50;
        int reachable = 0;
        int unreachable = 0;
        int issues = 0;
        Random random = new Random(2026);

        System.out.printf("Graph: %,d nodes, %,d edges%n",
                graph.nodeCount, graph.edgeCount);

        for (int i = 0; i < pairs; i++) {
            int start = random.nextInt(graph.nodeCount);
            int end = random.nextInt(graph.nodeCount);

            Optional<Dijkstra.TimeResult> baseline =
                    Dijkstra.shortestTravelTime(graph, start, end);

            List<Optional<Dijkstra.TimeResult>> results = List.of(
                    baseline,
                    AStar.shortestTravelTime(graph, start, end),
                    BidirectionalDijkstra.shortestTravelTime(
                            graph, reverse, start, end)
            );

            String[] names = {"Dijkstra", "A*", "Bidirectional"};

            if (baseline.isPresent()) {
                reachable++;
            } else {
                unreachable++;
            }

            for (int j = 0; j < results.size(); j++) {
                Optional<Dijkstra.TimeResult> candidate = results.get(j);

                if (candidate.isPresent() != baseline.isPresent()) {
                    issues++;
                    System.out.printf("%s reachability mismatch: %d -> %d%n",
                            names[j], start, end);
                    continue;
                }

                if (candidate.isPresent()) {
                    Dijkstra.TimeResult route = candidate.get();

                    if (Math.abs(route.timeSeconds()
                            - baseline.get().timeSeconds()) > 0.01) {
                        issues++;
                        System.out.printf("%s time mismatch: %d -> %d%n",
                                names[j], start, end);
                    }

                    String problem = validatePath(graph, start, end, route);
                    if (problem != null) {
                        issues++;
                        System.out.printf("%s path issue: %d -> %d: %s%n",
                                names[j], start, end, problem);
                    }
                }
            }

            if ((i + 1) % 10 == 0) {
                System.out.printf("Completed %d / %d%n", i + 1, pairs);
            }
        }

        System.out.printf(
                "Reachable: %d; unreachable: %d; issues: %d%n",
                reachable, unreachable, issues);

        if (issues > 0) {
            throw new IllegalStateException("Time routing comparison found issues");
        }
    }

    private static String validatePath(
            RoadGraph graph, int start, int end, Dijkstra.TimeResult result) {

        List<Integer> path = result.path();

        if (path.isEmpty() || path.get(0) != start
                || path.get(path.size() - 1) != end) {
            return "wrong start or end";
        }

        double totalSeconds = 0;

        for (int i = 0; i + 1 < path.size(); i++) {
            int u = path.get(i);
            int v = path.get(i + 1);

            if (u < 0 || u >= graph.nodeCount || v < 0 || v >= graph.nodeCount) {
                return "node index outside graph";
            }

            double edgeTime = Double.POSITIVE_INFINITY;
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                if (graph.to[edge] == v) {
                    edgeTime = Math.min(edgeTime, graph.time[edge]);
                }
            }

            if (Double.isInfinite(edgeTime)) {
                return "missing directed edge " + u + " -> " + v;
            }
            totalSeconds += edgeTime;
        }

        if (Math.abs(totalSeconds - result.timeSeconds()) > 0.01) {
            return "path time does not match reported time";
        }

        return null;
    }
}