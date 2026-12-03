package com.parth.routing.graph;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

public class SnapBenchmark {

    public static void main(String[] args) throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(
                Path.of("data/bangalore-graph.bin"));

        if (graph.nodeCount == 0) {
            throw new IllegalStateException("Graph is empty");
        }

        int warmups = 50;
        int samples = 100;
        Random random = new Random(2026);

        // Sample existing node coordinates to make the run reproducible.
        int[] nodes = new int[warmups + samples];
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = random.nextInt(graph.nodeCount);
        }

        for (int i = 0; i < warmups; i++) {
            int node = nodes[i];
            NodeSnapper.nearestNode(graph, graph.lat[node], graph.lng[node])
                    .orElseThrow();
        }

        long[] times = new long[samples];
        int checksum = 0;

        for (int i = 0; i < samples; i++) {
            int node = nodes[warmups + i];

            long started = System.nanoTime();
            int snapped = NodeSnapper.nearestNode(
                    graph, graph.lat[node], graph.lng[node]).orElseThrow();
            times[i] = System.nanoTime() - started;

            checksum ^= snapped;
        }

        Arrays.sort(times);
        double medianMs = times[(samples - 1) / 2] / 1_000_000.0;
        double p95Ms = times[(int) Math.ceil(samples * 0.95) - 1]
                / 1_000_000.0;

        System.out.printf("Graph: %,d nodes%n", graph.nodeCount);
        System.out.printf("Snap samples: %d; warmups: %d%n", samples, warmups);
        System.out.printf("Single snap: median %.3f ms; p95 %.3f ms%n",
                medianMs, p95Ms);
        System.out.println("Checksum: " + checksum);
    }
}