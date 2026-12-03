package com.parth.routing.graph;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@RestController
public class RouteController {

    private static final Path GRAPH_FILE = Path.of("data/bangalore-graph.bin");

    // Initial limit: reject points more than 2 km from the nearest node.
    private static final double MAX_SNAP_DISTANCE_METERS = 2_000;

    private volatile RoadGraph graph;

    private synchronized RoadGraph getGraph() {
        if (graph == null) {
            try {
                graph = GraphLoader.loadBinary(GRAPH_FILE);
                System.out.printf("Loaded graph: %,d nodes, %,d edges%n",
                        graph.nodeCount, graph.edgeCount);
            } catch (IOException e) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Could not load data/bangalore-graph.bin. "
                                + "Run GraphLoaderTest first.",
                        e
                );
            }
        }
        return graph;
    }

    public record Point(double lat, double lng) {}

    public record RouteResponse(
            double distanceMeters,
            double startSnapDistanceMeters,
            double endSnapDistanceMeters,
            List<Point> path
    ) {}

    @GetMapping("/api/route")
    public RouteResponse route(
            @RequestParam("startLat") double startLat,
            @RequestParam("startLng") double startLng,
            @RequestParam("endLat") double endLat,
            @RequestParam("endLng") double endLng) {

        RoadGraph g = getGraph();

        int start;
        int end;
        try {
            start = NodeSnapper.nearestNode(g, startLat, startLng)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE, "Graph is empty"));
            end = NodeSnapper.nearestNode(g, endLat, endLng)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE, "Graph is empty"));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid coordinates", e);
        }

        double startSnapDistance = GraphLoader.haversineMeters(
                startLat, startLng, g.lat[start], g.lng[start]);
        double endSnapDistance = GraphLoader.haversineMeters(
                endLat, endLng, g.lat[end], g.lng[end]);

        if (startSnapDistance > MAX_SNAP_DISTANCE_METERS
                || endSnapDistance > MAX_SNAP_DISTANCE_METERS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A point is too far from the road graph"
            );
        }

        Dijkstra.Result result = Dijkstra.shortestPath(g, start, end)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No route found between the snapped nodes"));

        List<Point> path = result.path().stream()
                .map(node -> new Point(g.lat[node], g.lng[node]))
                .toList();

        return new RouteResponse(
                result.distanceMeters(),
                startSnapDistance,
                endSnapDistance,
                path
        );
    }
}