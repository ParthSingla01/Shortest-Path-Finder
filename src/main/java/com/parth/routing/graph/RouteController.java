package com.parth.routing.graph;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@RestController
public class RouteController {
    private final RouteCache routeCache;

    public RouteController(RouteCache routeCache) {
        this.routeCache = routeCache;
    }

    private RoadGraph fingerprintSource;
    private String fingerprint;

    private synchronized String getFingerprint(RoadGraph source) {
        if (fingerprint == null || fingerprintSource != source) {
            fingerprint = GraphFingerprint.sha256(source);
            fingerprintSource = source;
        }
        return fingerprint;
    }

    @Value("${routing.graph.file:data/bangalore-graph.bin}")
    private String graphFile = "data/bangalore-graph.bin";

    // Initial limit: reject points more than 2 km from the nearest node.
    private static final double MAX_SNAP_DISTANCE_METERS = 2_000;

    private volatile RoadGraph graph;

    private RoadGraph reverseGraph;
    private RoadGraph reverseSource;

    private LatitudeSnapIndex snapIndex;
    private RoadGraph snapIndexSource;

    private synchronized LatitudeSnapIndex getSnapIndex(RoadGraph source) {
        if (snapIndex == null || snapIndexSource != source) {
            snapIndex = new LatitudeSnapIndex(source);
            snapIndexSource = source;
        }
        return snapIndex;
    }

    private synchronized RoadGraph getReverseGraph(RoadGraph source) {
        if (reverseGraph == null || reverseSource != source) {
            reverseGraph = ReverseGraph.build(source);
            reverseSource = source;
        }
        return reverseGraph;
    }

    private synchronized RoadGraph getGraph() {
        if (graph == null) {
            try {
                graph = GraphLoader.loadBinary(Path.of(graphFile));
                System.out.printf("Loaded graph from %s: %,d nodes, %,d edges%n",
                        graphFile, graph.nodeCount, graph.edgeCount);
            } catch (IOException e) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Could not load configured graph file: " + graphFile,
                        e
                );
            }
        }
        return graph;
    }

    public record Point(double lat, double lng) {}

    public record RouteResponse(
            Double distanceMeters,
            Double estimatedTimeSeconds,
            double startSnapDistanceMeters,
            double endSnapDistanceMeters,
            List<Point> path
    ) {}

    public record SnapDistanceError(
            String code,
            boolean startTooFar,
            boolean endTooFar
    ) {}

    private static final class SnapDistanceException extends RuntimeException {
        final boolean startTooFar;
        final boolean endTooFar;

        SnapDistanceException(boolean startTooFar, boolean endTooFar) {
            this.startTooFar = startTooFar;
            this.endTooFar = endTooFar;
        }
    }

    @ExceptionHandler(SnapDistanceException.class)
    public ResponseEntity<SnapDistanceError> handleSnapDistance(
            SnapDistanceException exception) {
        return ResponseEntity.badRequest().body(new SnapDistanceError(
                "SNAP_TOO_FAR",
                exception.startTooFar,
                exception.endTooFar
        ));
    }

    @GetMapping("/api/route")
    public RouteResponse route(
            @RequestParam("startLat") double startLat,
            @RequestParam("startLng") double startLng,
            @RequestParam("endLat") double endLat,
            @RequestParam("endLng") double endLng,
            @RequestParam(value = "algorithm", defaultValue = "dijkstra")
            String algorithm,
            @RequestParam(value = "mode", defaultValue = "distance")
            String mode,
            @RequestParam(value = "avoidHighways", defaultValue = "false")
            boolean avoidHighways) {

        RoadGraph g = getGraph();
        if (avoidHighways && !g.hasRoadFlags()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Cannot avoid highways: the loaded graph has no road classifications"
            );
        }
        LatitudeSnapIndex index = getSnapIndex(g);

        int start;
        int end;
        try {
            start = index.nearestNode(startLat, startLng)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.SERVICE_UNAVAILABLE, "Graph is empty"));
            end = index.nearestNode(endLat, endLng)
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

        boolean startTooFar = startSnapDistance > MAX_SNAP_DISTANCE_METERS;
        boolean endTooFar = endSnapDistance > MAX_SNAP_DISTANCE_METERS;

        if (startTooFar || endTooFar) {
            throw new SnapDistanceException(startTooFar, endTooFar);
        }

        String selectedAlgorithm = algorithm.toLowerCase(java.util.Locale.ROOT);
        String selectedMode = mode.toLowerCase(java.util.Locale.ROOT);

        if (!List.of("dijkstra", "astar", "bidirectional")
                .contains(selectedAlgorithm)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unknown algorithm");
        }

        if (!List.of("distance", "time").contains(selectedMode)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unknown mode. Use distance or time.");
        }

        String cacheKey = RouteCacheKey.of(
                getFingerprint(g),
                start,
                end,
                selectedAlgorithm,
                selectedMode,
                avoidHighways
        );

        var cached = routeCache.get(cacheKey, start, end, g.nodeCount);

        if (cached.isPresent()) {
            RouteCache.CachedRoute cachedRoute = cached.get();

            List<Point> cachedPath = cachedRoute.path().stream()
                    .map(node -> new Point(g.lat[node], g.lng[node]))
                    .toList();

            return new RouteResponse(
                    "distance".equals(selectedMode) ? cachedRoute.cost() : null,
                    "time".equals(selectedMode) ? cachedRoute.cost() : null,
                    startSnapDistance,
                    endSnapDistance,
                    cachedPath
            );
        }

        Double distanceMeters = null;
        Double estimatedTimeSeconds = null;
        List<Integer> nodePath;

        if ("distance".equals(selectedMode)) {
            var routeResult = switch (selectedAlgorithm) {
                case "dijkstra" -> Dijkstra.shortestPath(
                        g, start, end, avoidHighways);
                case "astar" -> AStar.shortestPath(
                        g, start, end, avoidHighways);
                case "bidirectional" -> BidirectionalDijkstra.shortestPath(
                        g, getReverseGraph(g), start, end, avoidHighways);
                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown algorithm");
            };

            Dijkstra.Result result = routeResult.orElseThrow(
                    () -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "No route found between the snapped nodes"));

            distanceMeters = result.distanceMeters();
            nodePath = result.path();

        } else if ("time".equals(selectedMode)) {
            var routeResult = switch (selectedAlgorithm) {
                case "dijkstra" -> Dijkstra.shortestTravelTime(
                        g, start, end, avoidHighways);
                case "astar" -> AStar.shortestTravelTime(
                        g, start, end, avoidHighways);
                case "bidirectional" -> BidirectionalDijkstra.shortestTravelTime(
                        g, getReverseGraph(g), start, end, avoidHighways);
                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Unknown algorithm");
            };

            Dijkstra.TimeResult result = routeResult.orElseThrow(
                    () -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "No route found between the snapped nodes"));

            estimatedTimeSeconds = result.timeSeconds();
            nodePath = result.path();

        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unknown mode. Use distance or time.");
        }

        Double optimizedCost = "distance".equals(selectedMode)
                ? distanceMeters
                : estimatedTimeSeconds;

        routeCache.put(
                cacheKey,
                new RouteCache.CachedRoute(optimizedCost, nodePath),
                start,
                end,
                g.nodeCount
        );

        List<Point> path = nodePath.stream()
                .map(node -> new Point(g.lat[node], g.lng[node]))
                .toList();

        return new RouteResponse(
                distanceMeters,
                estimatedTimeSeconds,
                startSnapDistance,
                endSnapDistance,
                path
        );
    }
}