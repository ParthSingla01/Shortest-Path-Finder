package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class MetroAirportAlgorithmComparisonTest {

    @Test
    void compareAlgorithmsFromCityToAirportArea() throws Exception {
        RoadGraph graph = GraphLoader.loadBinary(Path.of(
                "data/bangalore-metro-airport-261130-classified.bin"));

        LatitudeSnapIndex index = new LatitudeSnapIndex(graph);
        RoadGraph reverse = ReverseGraph.build(graph);

        int start = index.nearestNode(12.9782941, 77.6386519)
                .orElseThrow();
        int end = index.nearestNode(13.1989, 77.7056)
                .orElseThrow();

        List<Integer> normalDistancePath = null;

        for (boolean avoid : new boolean[]{false, true}) {
            var dijkstraDistance = Dijkstra.shortestPath(
                    graph, start, end, avoid).orElseThrow();

            var aStarDistance = AStar.shortestPath(
                    graph, start, end, avoid).orElseThrow();

            var bidirectionalDistance =
                    BidirectionalDijkstra.shortestPath(
                                    graph, reverse, start, end, avoid)
                            .orElseThrow();

            assertEquals(dijkstraDistance.distanceMeters(),
                    aStarDistance.distanceMeters(), 0.01);

            assertEquals(dijkstraDistance.distanceMeters(),
                    bidirectionalDistance.distanceMeters(), 0.01);

            var dijkstraTime = Dijkstra.shortestTravelTime(
                    graph, start, end, avoid).orElseThrow();

            var aStarTime = AStar.shortestTravelTime(
                    graph, start, end, avoid).orElseThrow();

            var bidirectionalTime =
                    BidirectionalDijkstra.shortestTravelTime(
                                    graph, reverse, start, end, avoid)
                            .orElseThrow();

            assertEquals(dijkstraTime.timeSeconds(),
                    aStarTime.timeSeconds(), 0.01);

            assertEquals(dijkstraTime.timeSeconds(),
                    bidirectionalTime.timeSeconds(), 0.01);

            System.out.printf(
                    "avoidHighways=%s: distance=%.3f m, time=%.3f s; "
                            + "all three algorithms agree%n",
                    avoid,
                    dijkstraDistance.distanceMeters(),
                    dijkstraTime.timeSeconds());

            if (!avoid) {
                normalDistancePath = dijkstraDistance.path();
            } else {
                System.out.printf(
                        "Dijkstra distance paths identical: %s%n",
                        normalDistancePath.equals(dijkstraDistance.path()));
            }
        }
    }
}