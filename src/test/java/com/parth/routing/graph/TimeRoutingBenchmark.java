package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.Random;

public class TimeRoutingBenchmark {

    private static final String[] NAMES = {
            "Dijkstra", "A*", "Bidirectional Dijkstra"
    };

    private record TimedRun(Optional<Dijkstra.TimeResult> result, long nanos) {}

    public static void main(String[] args) throws Exception {
        int pairs = args.length > 0 ? Integer.parseInt(args[0]) : 50;
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 2026L;
        boolean avoidHighways = args.length > 2 && Boolean.parseBoolean(args[2]);
        int warmupPairs = 50;
        if (pairs <= 0) {
            throw new IllegalArgumentException("Number of pairs must be positive");
        }

        Path graphPath = args.length > 3
                ? Path.of(args[3])
                : Path.of("data/bangalore-classified.bin");

        System.out.printf("Graph file: %s%n", graphPath.toAbsolutePath().normalize());
        RoadGraph graph = GraphLoader.loadBinary(graphPath);

        if (avoidHighways && !graph.hasRoadFlags()) {
            throw new IllegalStateException("Graph has no road classifications");
        }

        if (graph.nodeCount == 0) {
            throw new IllegalStateException("Graph is empty");
        }

        RoadGraph reverse = ReverseGraph.build(graph);
        double timeFactor = TimeHeuristic.scaleFor(graph);

        System.out.printf("Graph: %,d nodes, %,d edges%n",
                graph.nodeCount, graph.edgeCount);
        System.out.printf("Time heuristic factor: %.12f seconds/meter%n", timeFactor);

        Random random = new Random(seed);
        System.out.printf("Seed: %d; warmup pairs: %d%n", seed, warmupPairs);
        System.out.println("Warming up...");
        for (int i = 0; i < warmupPairs; i++) {
            int start = random.nextInt(graph.nodeCount);
            int end = random.nextInt(graph.nodeCount);

            for (int algorithm = 0; algorithm < NAMES.length; algorithm++) {
                run(algorithm, graph, reverse, start, end, avoidHighways);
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

            // Rotate the order in which algorithms are measured.
            for (int offset = 0; offset < NAMES.length; offset++) {
                int algorithm = (i + offset) % NAMES.length;
                results[algorithm] = run(algorithm, graph, reverse, start, end, avoidHighways);
                times[algorithm][i] = results[algorithm].nanos();
            }

            Optional<Dijkstra.TimeResult> baseline = results[0].result();

            if (baseline.isPresent()) {
                reachable++;
            } else {
                unreachable++;
            }

            for (int algorithm = 1; algorithm < NAMES.length; algorithm++) {
                Optional<Dijkstra.TimeResult> candidate = results[algorithm].result();

                if (candidate.isPresent() != baseline.isPresent()) {
                    issues++;
                    System.out.printf("%s reachability mismatch: %d -> %d%n",
                            NAMES[algorithm], start, end);
                } else if (candidate.isPresent()
                        && Math.abs(candidate.get().timeSeconds()
                        - baseline.get().timeSeconds()) > 0.01) {
                    issues++;
                    System.out.printf("%s time mismatch: %d -> %d%n",
                            NAMES[algorithm], start, end);
                }
            }

            if ((i + 1) % 10 == 0) {
                System.out.printf("Completed %d / %d%n", i + 1, pairs);
            }
        }

        System.out.printf("%nReachable: %d; unreachable: %d; issues: %d%n",
                reachable, unreachable, issues);

        System.out.printf("Graph fingerprint: %s%n", GraphFingerprint.sha256(graph));
        System.out.printf("Avoid highways: %s%n", avoidHighways);
        System.out.printf("Java: %s; OS: %s %s%n",
                System.getProperty("java.version"),
                System.getProperty("os.name"),
                System.getProperty("os.arch"));

        for (int i = 0; i < NAMES.length; i++) {
            printTiming(NAMES[i], times[i]);
        }

        if (issues > 0) {
            throw new IllegalStateException(
                    "Time-routing algorithms disagreed");
        }
    }

    private static TimedRun run(
            int algorithm, RoadGraph graph, RoadGraph reverse,
            int start, int end, boolean avoidHighways) {

        long started = System.nanoTime();

        Optional<Dijkstra.TimeResult> result = switch (algorithm) {
            case 0 -> Dijkstra.shortestTravelTime(
                    graph, start, end, avoidHighways);
            case 1 -> AStar.shortestTravelTime(
                    graph, start, end, avoidHighways);
            case 2 -> BidirectionalDijkstra.shortestTravelTime(
                    graph, reverse, start, end, avoidHighways);
            default -> throw new IllegalArgumentException("Unknown algorithm");
        };

        return new TimedRun(result, System.nanoTime() - started);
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