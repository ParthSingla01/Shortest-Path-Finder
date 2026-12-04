package com.parth.routing.graph;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Computes a stable fingerprint of the graph data used by routing.
 *
 * Graph arrays must not be modified after loading.
 */
public final class GraphFingerprint {

    private GraphFingerprint() {}

    public static String sha256(RoadGraph graph) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            try (DataOutputStream out = new DataOutputStream(
                    new BufferedOutputStream(
                            new DigestOutputStream(
                                    OutputStream.nullOutputStream(), digest)))) {

                // Change this marker if the fingerprint format changes.
                out.writeUTF("routing-graph-v1");

                out.writeInt(graph.nodeCount);
                out.writeInt(graph.edgeCount);

                for (int value : graph.head) out.writeInt(value);
                for (int value : graph.to) out.writeInt(value);
                for (float value : graph.dist) out.writeFloat(value);
                for (float value : graph.time) out.writeFloat(value);
                for (double value : graph.lat) out.writeDouble(value);
                for (double value : graph.lng) out.writeDouble(value);

                out.writeBoolean(graph.hasRoadFlags());
                if (graph.hasRoadFlags()) {
                    out.write(graph.roadFlags);
                }
            }

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new IllegalStateException("Could not fingerprint graph", e);
        }
    }
}