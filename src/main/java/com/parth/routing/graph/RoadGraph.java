package com.parth.routing.graph;

/**
 * In-memory road graph in Compressed Sparse Row (CSR) format.
 *
 * <p>Edges of node {@code u} occupy indices {@code [head[u], head[u+1])}
 * in the {@code to} / {@code dist} / {@code time} arrays. Contiguous arrays
 * keep the graph cache-friendly and avoid per-request database access.
 */
public class RoadGraph {

    public final int nodeCount;
    public final int edgeCount;
    public final int[] head;    // size nodeCount + 1 — CSR start offset per node
    public final int[] to;      // size edgeCount — target node of each edge
    public final float[] dist;  // size edgeCount — edge length in meters
    public final float[] time;  // size edgeCount — edge travel time in seconds
    public final double[] lat;  // size nodeCount — node latitude
    public final double[] lng;  // size nodeCount — node longitude

    public RoadGraph(int nodeCount, int edgeCount, int[] head, int[] to,
                     float[] dist, float[] time, double[] lat, double[] lng) {
        this.nodeCount = nodeCount;
        this.edgeCount = edgeCount;
        this.head = head;
        this.to = to;
        this.dist = dist;
        this.time = time;
        this.lat = lat;
        this.lng = lng;
    }
}
