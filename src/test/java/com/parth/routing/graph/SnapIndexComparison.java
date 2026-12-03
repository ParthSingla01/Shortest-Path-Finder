package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

public class SnapIndexComparison {

    private record TimedSnap(int node, long nanos) {}

    public static void main(String[] args) throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-graph.bin"));

        if (graph.nodeCount == 0) {
            throw new IllegalStateException("Graph is empty");
        }

        long buildStarted = System.nanoTime();
        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);
        double buildMs = (System.nanoTime() - buildStarted) / 1_000_000.0;

        int warmups = 50;
        int samples = 200;
        Random random = new Random(2026);

        double[] latitudes = new double[warmups + samples];
        double[] longitudes = new double[warmups + samples];

        // Sample graph nodes and add a small offset to simulate off-node clicks.
        for (int i = 0; i < latitudes.length; i++) {
            int node = random.nextInt(graph.nodeCount);

            latitudes[i] = clamp(
                    graph.lat[node] + (random.nextDouble() - 0.5) * 0.004,
                    -90, 90);
            longitudes[i] = clamp(
                    graph.lng[node] + (random.nextDouble() - 0.5) * 0.004,
                    -180, 180);
        }

        for (int i = 0; i < warmups; i++) {
            linear(graph, latitudes[i], longitudes[i]);
            indexed(index, latitudes[i], longitudes[i]);
        }

        long[] linearTimes = new long[samples];
        long[] indexedTimes = new long[samples];
        int mismatches = 0;

        for (int i = 0; i < samples; i++) {
            double lat = latitudes[warmups + i];
            double lng = longitudes[warmups + i];

            TimedSnap a;
            TimedSnap b;

            // Alternate order to reduce systematic ordering bias.
            if (i % 2 == 0) {
                a = linear(graph, lat, lng);
                b = indexed(index, lat, lng);
            } else {
                b = indexed(index, lat, lng);
                a = linear(graph, lat, lng);
            }

            linearTimes[i] = a.nanos();
            indexedTimes[i] = b.nanos();

            if (a.node() != b.node()) {
                mismatches++;
                System.out.printf(
                        "Mismatch at %.7f, %.7f: linear=%d, indexed=%d%n",
                        lat, lng, a.node(), b.node());
            }
        }

        System.out.printf("Graph: %,d nodes%n", graph.nodeCount);
        System.out.printf("Index build: %.3f ms%n", buildMs);
        System.out.printf("Samples: %d; warmups: %d; mismatches: %d%n",
                samples, warmups, mismatches);

        printTiming("Linear", linearTimes);
        printTiming("Latitude index", indexedTimes);

        if (mismatches > 0) {
            throw new IllegalStateException(
                    "Index disagreed with linear snapper");
        }
    }

    private static TimedSnap linear(RoadGraph graph, double lat, double lng) {
        long start = System.nanoTime();
        int node = NodeSnapper.nearestNode(graph, lat, lng).orElseThrow();
        return new TimedSnap(node, System.nanoTime() - start);
    }

    private static TimedSnap indexed(
            LatitudeSnapIndex index, double lat, double lng) {

        long start = System.nanoTime();
        int node = index.nearestNode(lat, lng).orElseThrow();
        return new TimedSnap(node, System.nanoTime() - start);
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

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}