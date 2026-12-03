package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public class RoutingComparison {

    private static final String[] NAMES = {
            "Dijkstra", "A*", "Bidirectional Dijkstra"
    };

    private record TimedRun(Optional<Dijkstra.Result> result, long nanos) {}

    public static void main(String[] args) throws Exception {
        int pairs = args.length > 0 ? Integer.parseInt(args[0]) : 50;
        if (pairs <= 0) {
            throw new IllegalArgumentException("Number of pairs must be positive");
        }

        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-graph.bin"));

        if (graph.nodeCount == 0) {
            throw new IllegalStateException("Graph has no nodes");
        }

        long reverseStart = System.nanoTime();
        RoadGraph reverse = ReverseGraph.build(graph);
        double reverseBuildMs = (System.nanoTime() - reverseStart) / 1_000_000.0;

        System.out.printf("Graph: %,d nodes, %,d edges%n",
                graph.nodeCount, graph.edgeCount);
        System.out.printf("Reverse graph build: %.3f ms%n", reverseBuildMs);

        Random random = new Random(2026);

        System.out.println("Warming up...");
        for (int i = 0; i < 10; i++) {
            int start = random.nextInt(graph.nodeCount);
            int end = random.nextInt(graph.nodeCount);

            for (int algorithm = 0; algorithm < NAMES.length; algorithm++) {
                run(algorithm, graph, reverse, start, end);
            }
        }

        long[][] times = new long[NAMES.length][pairs];
        int reachable = 0;
        int unreachable = 0;
        int issues = 0;

        System.out.printf("Comparing %,d pairs...%n", pairs);

        for (int i = 0; i < pairs; i++) {
            int start = random.nextInt(graph.nodeCount);
            int end = random.nextInt(graph.nodeCount);

            TimedRun[] results = new TimedRun[NAMES.length];

            // Rotate execution order between pairs.
            for (int offset = 0; offset < NAMES.length; offset++) {
                int algorithm = (i + offset) % NAMES.length;
                results[algorithm] = run(algorithm, graph, reverse, start, end);
                times[algorithm][i] = results[algorithm].nanos();
            }

            Optional<Dijkstra.Result> baseline = results[0].result();
            if (baseline.isPresent()) {
                reachable++;
            } else {
                unreachable++;
            }

            for (int algorithm = 0; algorithm < NAMES.length; algorithm++) {
                Optional<Dijkstra.Result> result = results[algorithm].result();

                if (result.isPresent() != baseline.isPresent()) {
                    issues++;
                    System.out.printf("%s reachability mismatch: %d -> %d%n",
                            NAMES[algorithm], start, end);
                    continue;
                }

                if (result.isPresent()) {
                    Dijkstra.Result route = result.get();

                    if (Math.abs(route.distanceMeters()
                            - baseline.get().distanceMeters()) > 0.01) {
                        issues++;
                        System.out.printf("%s distance mismatch: %d -> %d%n",
                                NAMES[algorithm], start, end);
                    }

                    String pathIssue = validatePath(graph, start, end, route);
                    if (pathIssue != null) {
                        issues++;
                        System.out.printf("%s invalid path %d -> %d: %s%n",
                                NAMES[algorithm], start, end, pathIssue);
                    }
                }
            }

            if ((i + 1) % 10 == 0) {
                System.out.printf("Completed %d / %d%n", i + 1, pairs);
            }
        }

        System.out.printf("%nReachable: %d; unreachable: %d; issues: %d%n",
                reachable, unreachable, issues);

        for (int i = 0; i < NAMES.length; i++) {
            printTiming(NAMES[i], times[i]);
        }

        if (issues > 0) {
            throw new IllegalStateException(
                    "Comparison found issues. Investigate before proceeding.");
        }
    }

    private static TimedRun run(
            int algorithm, RoadGraph graph, RoadGraph reverse, int start, int end) {

        long started = System.nanoTime();

        Optional<Dijkstra.Result> result = switch (algorithm) {
            case 0 -> Dijkstra.shortestPath(graph, start, end);
            case 1 -> AStar.shortestPath(graph, start, end);
            case 2 -> BidirectionalDijkstra.shortestPath(graph, reverse, start, end);
            default -> throw new IllegalArgumentException("Unknown algorithm");
        };

        return new TimedRun(result, System.nanoTime() - started);
    }

    private static String validatePath(
            RoadGraph graph, int start, int end, Dijkstra.Result result) {

        List<Integer> path = result.path();

        if (path.isEmpty() || path.get(0) != start
                || path.get(path.size() - 1) != end) {
            return "wrong start or end";
        }

        double total = 0;

        for (int i = 0; i + 1 < path.size(); i++) {
            int u = path.get(i);
            int v = path.get(i + 1);

            if (u < 0 || u >= graph.nodeCount || v < 0 || v >= graph.nodeCount) {
                return "node index outside graph";
            }

            double edgeDistance = Double.POSITIVE_INFINITY;
            for (int edge = graph.head[u]; edge < graph.head[u + 1]; edge++) {
                if (graph.to[edge] == v) {
                    edgeDistance = Math.min(edgeDistance, graph.dist[edge]);
                }
            }

            if (Double.isInfinite(edgeDistance)) {
                return "missing directed edge " + u + " -> " + v;
            }
            total += edgeDistance;
        }

        if (Math.abs(total - result.distanceMeters()) > 0.01) {
            return "path distance does not match reported distance";
        }

        return null;
    }

    private static void printTiming(String name, long[] times) {
        long[] sorted = times.clone();
        Arrays.sort(sorted);

        int medianIndex = (sorted.length - 1) / 2;
        int p95Index = (int) Math.ceil(sorted.length * 0.95) - 1;

        System.out.printf("%s: median %.3f ms; p95 %.3f ms%n",
                name,
                sorted[medianIndex] / 1_000_000.0,
                sorted[p95Index] / 1_000_000.0);
    }
}