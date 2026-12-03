package com.parth.routing.graph;

import java.nio.file.Files;
import java.nio.file.Path;

public class GraphBuild {

    public static void main(String[] args) throws Exception {
        Path json = Path.of(args.length > 0
                ? args[0] : "data/bangalore.json");
        Path binary = Path.of(args.length > 1
                ? args[1] : "data/bangalore-graph.bin");

        if (!Files.isRegularFile(json)) {
            throw new IllegalStateException("JSON file not found: " + json);
        }

        // Avoid accidentally replacing an existing graph.
        if (Files.exists(binary)) {
            throw new IllegalStateException(
                    "Output already exists: " + binary
                            + ". Back it up or choose a different output path.");
        }

        RoadGraph graph = GraphLoader.load(json);
        GraphLoader.save(graph, binary);

        System.out.printf("Saved %,d nodes and %,d edges to %s%n",
                graph.nodeCount, graph.edgeCount, binary);
    }
}