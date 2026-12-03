package com.parth.routing.graph;

import java.util.Arrays;
import java.util.Comparator;
import java.util.OptionalInt;

public class LatitudeSnapIndex {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private final RoadGraph graph;
    private final int[] order;

    public LatitudeSnapIndex(RoadGraph graph) {
        this.graph = graph;

        Integer[] nodes = new Integer[graph.nodeCount];
        for (int i = 0; i < graph.nodeCount; i++) {
            validateCoordinates(graph.lat[i], graph.lng[i]);
            nodes[i] = i;
        }

        Arrays.sort(nodes, Comparator.comparingDouble(i -> graph.lat[i]));

        order = new int[nodes.length];
        for (int i = 0; i < nodes.length; i++) {
            order[i] = nodes[i];
        }
    }

    public OptionalInt nearestNode(double latitude, double longitude) {
        validateCoordinates(latitude, longitude);

        if (order.length == 0) {
            return OptionalInt.empty();
        }

        // Find the first node whose latitude is >= the query latitude.
        int low = 0;
        int high = order.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            if (graph.lat[order[mid]] < latitude) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }

        int left = low - 1;
        int right = low;
        int bestNode = -1;
        double bestMeters = Double.POSITIVE_INFINITY;

        while (left >= 0 || right < order.length) {
            double leftGap = left >= 0
                    ? Math.abs(latitude - graph.lat[order[left]])
                    : Double.POSITIVE_INFINITY;
            double rightGap = right < order.length
                    ? Math.abs(latitude - graph.lat[order[right]])
                    : Double.POSITIVE_INFINITY;

            int node;
            double latitudeGap;

            if (leftGap <= rightGap) {
                node = order[left--];
                latitudeGap = leftGap;
            } else {
                node = order[right++];
                latitudeGap = rightGap;
            }

            // Latitude difference is a lower bound on spherical distance.
            double lowerBound = Math.toRadians(latitudeGap) * EARTH_RADIUS_METERS;
            if (lowerBound > bestMeters + 0.000001) {
                break;
            }

            double distance = GraphLoader.haversineMeters(
                    latitude, longitude, graph.lat[node], graph.lng[node]);

            if (distance < bestMeters
                    || (distance == bestMeters && node < bestNode)) {
                bestMeters = distance;
                bestNode = node;
            }
        }

        return OptionalInt.of(bestNode);
    }

    private static void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90
                || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Invalid latitude or longitude");
        }
    }
}