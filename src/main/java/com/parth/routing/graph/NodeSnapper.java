package com.parth.routing.graph;

import java.util.OptionalInt;

public class NodeSnapper {

    /**
     * Finds the graph node closest to the supplied latitude and longitude.
     * Returns empty if the graph has no nodes.
     */
    public static OptionalInt nearestNode(
            RoadGraph graph, double latitude, double longitude) {

        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Invalid latitude or longitude");
        }

        int nearest = -1;
        double bestDistance = Double.POSITIVE_INFINITY;

        for (int i = 0; i < graph.nodeCount; i++) {
            double distance = GraphLoader.haversineMeters(
                    latitude, longitude, graph.lat[i], graph.lng[i]);

            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = i;
            }
        }

        return nearest == -1 ? OptionalInt.empty() : OptionalInt.of(nearest);
    }
}