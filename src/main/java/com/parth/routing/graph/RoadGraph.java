package com.parth.routing.graph;

/**
 * In-memory road graph in Compressed Sparse Row (CSR) format.
 *
 * Edges of node u occupy indices [head[u], head[u + 1]).
 */
public class RoadGraph {

    public static final byte FLAG_HIGHWAY = 1;

    public final int nodeCount;
    public final int edgeCount;
    public final int[] head;
    public final int[] to;
    public final float[] dist;
    public final float[] time;
    public final double[] lat;
    public final double[] lng;

    /**
     * One flag byte per edge, or null if road classifications are unknown.
     * Treat this array, like the other graph arrays, as read-only.
     */
    public final byte[] roadFlags;

    /**
     * Existing constructor: classifications are unknown.
     * Keeps existing callers and old graph loading compatible.
     */
    public RoadGraph(int nodeCount, int edgeCount, int[] head, int[] to,
                     float[] dist, float[] time, double[] lat, double[] lng) {
        this(nodeCount, edgeCount, head, to, dist, time, lat, lng, null);
    }

    /**
     * Constructor for graphs with per-edge classifications.
     */
    public RoadGraph(int nodeCount, int edgeCount, int[] head, int[] to,
                     float[] dist, float[] time, double[] lat, double[] lng,
                     byte[] roadFlags) {

        if (roadFlags != null && roadFlags.length != edgeCount) {
            throw new IllegalArgumentException(
                    "roadFlags must have one entry per edge");
        }

        this.nodeCount = nodeCount;
        this.edgeCount = edgeCount;
        this.head = head;
        this.to = to;
        this.dist = dist;
        this.time = time;
        this.lat = lat;
        this.lng = lng;
        this.roadFlags = roadFlags;
    }

    public boolean hasRoadFlags() {
        return roadFlags != null;
    }

    public boolean isHighway(int edge) {
        if (edge < 0 || edge >= edgeCount) {
            throw new IndexOutOfBoundsException("Invalid edge index: " + edge);
        }
        if (roadFlags == null) {
            throw new IllegalStateException("Road classifications are unavailable");
        }
        return (roadFlags[edge] & FLAG_HIGHWAY) != 0;
    }
}