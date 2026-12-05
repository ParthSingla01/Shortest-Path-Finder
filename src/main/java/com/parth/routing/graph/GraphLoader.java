package com.parth.routing.graph;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads an Overpass JSON export (data/bangalore.json) and builds a {@link RoadGraph}.
 *
 * <p>The Overpass query uses {@code out geom}, so every way carries its node
 * coordinates inline — no separate node lookup pass is needed.
 */

public class GraphLoader {

    // Negative magic number cannot be mistaken for a legacy node count.
    private static final int BINARY_MAGIC = 0xD2504732;
    private static final int BINARY_VERSION = 2;

    /** Highway values treated as drivable roads. Footways/cycleways/paths are excluded. */
    private static final Set<String> KEEP = Set.of(
            "motorway", "trunk", "primary", "secondary", "tertiary",
            "motorway_link", "trunk_link", "primary_link",
            "secondary_link", "tertiary_link",
            "unclassified", "residential", "service", "living_street",
            "motorroad", "road"
    );

    private static final Set<String> HIGHWAY_TYPES = Set.of(
            "motorway", "motorway_link",
            "trunk", "trunk_link",
            "motorroad"
    );

    static byte flagsForWay(String highway, JsonNode tags) {
        boolean restrictedType = HIGHWAY_TYPES.contains(highway);
        boolean motorroad = "yes".equalsIgnoreCase(
                tags.path("motorroad").asString("").trim());

        return (restrictedType || motorroad)
                ? RoadGraph.FLAG_HIGHWAY
                : (byte) 0;
    }

    /** Approximate speed limits (km/h) by road type, India-appropriate. */
    private static final Map<String, Integer> SPEED_KMH = Map.ofEntries(
            Map.entry("motorway", 100),
            Map.entry("trunk", 80),
            Map.entry("primary", 60),
            Map.entry("secondary", 50),
            Map.entry("tertiary", 40),
            Map.entry("unclassified", 40),
            Map.entry("residential", 30),
            Map.entry("service", 20),
            Map.entry("living_street", 20),
            Map.entry("motorroad", 80),
            Map.entry("road", 30),
            Map.entry("motorway_link", 60),
            Map.entry("trunk_link", 50),
            Map.entry("primary_link", 40),
            Map.entry("secondary_link", 30),
            Map.entry("tertiary_link", 30));


    public static RoadGraph load(Path jsonFile) throws IOException {
        JsonNode root = new ObjectMapper().readTree(jsonFile.toFile());
        JsonNode elements = root.get("elements");

        Map<Long, Integer> index = new HashMap<>();   // OSM node id -> graph index
        List<Double> lats = new ArrayList<>();
        List<Double> lngs = new ArrayList<>();
        List<Integer> from = new ArrayList<>();
        List<Integer> to = new ArrayList<>();
        List<Float> dist = new ArrayList<>();
        List<Float> time = new ArrayList<>();
        List<Byte> roadFlags = new ArrayList<>();

        for (JsonNode el : elements) {
            if (!"way".equals(el.get("type").asText())) continue;
            JsonNode tags = el.get("tags");
            if (tags == null || !tags.has("highway")) continue;
            String highway = tags.get("highway").asText();
            if (!KEEP.contains(highway) || !isAllowedForCars(tags)) continue;
            byte flags = flagsForWay(highway, tags);

            String oneway = tags.has("oneway") ? tags.get("oneway").asText() : null;
            boolean isRoundabout = tags.has("junction")
                    && "roundabout".equals(tags.get("junction").asText());

// Explicit oneway values take precedence over the roundabout default.
            boolean forwardOnly = isOneWay(oneway)
                    || (oneway == null && isRoundabout);
            boolean backwardOnly = "-1".equals(oneway);
            double speedMs = SPEED_KMH.getOrDefault(highway, 30) / 3.6;

            JsonNode nodeIds = el.get("nodes");
            JsonNode geom = el.get("geometry");   // parallel to nodeIds
            for (int i = 0; i + 1 < nodeIds.size(); i++) {
                long a = nodeIds.get(i).asLong();
                long b = nodeIds.get(i + 1).asLong();
                double aLat = geom.get(i).get("lat").asDouble();
                double aLon = geom.get(i).get("lon").asDouble();
                double bLat = geom.get(i + 1).get("lat").asDouble();
                double bLon = geom.get(i + 1).get("lon").asDouble();

                int u = index.computeIfAbsent(a, k -> { lats.add(aLat); lngs.add(aLon); return lats.size() - 1; });
                int v = index.computeIfAbsent(b, k -> { lats.add(bLat); lngs.add(bLon); return lats.size() - 1; });

                float d = (float) haversineMeters(aLat, aLon, bLat, bLon);
                float t = d / (float) speedMs;
                if (!backwardOnly) {
                    from.add(u);
                    to.add(v);
                    dist.add(d);
                    time.add(t);
                    roadFlags.add(flags);
                }

                if (!forwardOnly) {
                    from.add(v);
                    to.add(u);
                    dist.add(d);
                    time.add(t);
                    roadFlags.add(flags);
                }
            }
        }

        return toCsr(lats, lngs, from, to, dist, time, roadFlags);
    }

    /** Converts edge lists into Compressed Sparse Row arrays. */
    private static RoadGraph toCsr(List<Double> lats, List<Double> lngs,
                                   List<Integer> from, List<Integer> to,
                                   List<Float> dist, List<Float> time,
                                   List<Byte> roadFlags) {
        int n = lats.size();
        int m = from.size();

        int[] head = new int[n + 1];
        for (int u : from) head[u + 1]++;                       // out-degree per node
        for (int u = 0; u < n; u++) head[u + 1] += head[u];     // prefix sum -> start offsets

        int[] toArr = new int[m];
        float[] distArr = new float[m];
        float[] timeArr = new float[m];
        int[] fill = Arrays.copyOf(head, n);                    // next free slot per node
        byte[] flagsArr = new byte[m];
        for (int e = 0; e < m; e++) {
            int slot = fill[from.get(e)]++;
            toArr[slot] = to.get(e);
            distArr[slot] = dist.get(e);
            timeArr[slot] = time.get(e);
            flagsArr[slot] = roadFlags.get(e);
        }

        double[] latArr = lats.stream().mapToDouble(Double::doubleValue).toArray();
        double[] lngArr = lngs.stream().mapToDouble(Double::doubleValue).toArray();
        return new RoadGraph(n, m, head, toArr, distArr, timeArr, latArr, lngArr, flagsArr);
    }

    static boolean isOneWay(String oneway) {
        return "yes".equals(oneway) || "true".equals(oneway) || "1".equals(oneway);
    }

    static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double r = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }

    // ---------- binary save / load (fast startup in Phase 2) ----------

    public static void save(RoadGraph g, Path file) throws IOException {
        try (OutputStream fos = Files.newOutputStream(file);
             DataOutputStream out = new DataOutputStream(fos)) {

            out.writeInt(BINARY_MAGIC);
            out.writeInt(BINARY_VERSION);
            out.writeInt(g.nodeCount);
            out.writeInt(g.edgeCount);
            out.writeBoolean(g.hasRoadFlags());

            writeInts(out, g.head);
            writeInts(out, g.to);
            writeFloats(out, g.dist);
            writeFloats(out, g.time);
            writeDoubles(out, g.lat);
            writeDoubles(out, g.lng);

            if (g.hasRoadFlags()) {
                out.write(g.roadFlags);
            }
        }
    }

    public static RoadGraph loadBinary(Path file) throws IOException {
        try (InputStream fis = Files.newInputStream(file);
             DataInputStream in = new DataInputStream(new BufferedInputStream(fis))) {

            int first = in.readInt();
            int n;
            int m;
            boolean hasFlags;
            long headerBytes;

            if (first == BINARY_MAGIC) {
                int version = in.readInt();
                if (version != BINARY_VERSION) {
                    throw new IOException("Unsupported graph binary version: " + version);
                }

                n = in.readInt();
                m = in.readInt();

                int flagsMarker = in.readUnsignedByte();
                if (flagsMarker != 0 && flagsMarker != 1) {
                    throw new IOException("Invalid road-flags marker");
                }

                hasFlags = flagsMarker == 1;
                headerBytes = 17; // magic, version, counts, marker
            } else if (first >= 0) {
                // Legacy format: the first integer is the node count.
                n = first;
                m = in.readInt();
                hasFlags = false;
                headerBytes = 8;
            } else {
                throw new IOException("Unrecognized graph binary format");
            }

            if (n < 0 || n == Integer.MAX_VALUE || m < 0) {
                throw new IOException("Invalid graph node or edge count");
            }

            long expectedBytes = headerBytes
                    + 4L * (n + 1L)  // head
                    + 12L * m        // to, dist, time
                    + 16L * n        // lat, lng
                    + (hasFlags ? (long) m : 0L);

            if (Files.size(file) != expectedBytes) {
                throw new IOException("Graph binary has an unexpected size");
            }

            int[] head = readInts(in, n + 1);
            int[] to = readInts(in, m);
            float[] dist = readFloats(in, m);
            float[] time = readFloats(in, m);
            double[] lat = readDoubles(in, n);
            double[] lng = readDoubles(in, n);

            byte[] roadFlags = null;
            if (hasFlags) {
                roadFlags = new byte[m];
                in.readFully(roadFlags);
            }

            // Check the CSR structure before handing it to routing algorithms.
            if (head[0] != 0 || head[n] != m) {
                throw new IOException("Invalid CSR offsets");
            }
            for (int i = 0; i < n; i++) {
                if (head[i] < 0 || head[i] > head[i + 1] || head[i + 1] > m) {
                    throw new IOException("Invalid CSR offsets");
                }
            }
            for (int target : to) {
                if (target < 0 || target >= n) {
                    throw new IOException("Invalid edge target");
                }
            }

            return new RoadGraph(n, m, head, to, dist, time, lat, lng, roadFlags);
        }
    }

    private static void writeInts(DataOutputStream out, int[] a) throws IOException {
        for (int v : a) out.writeInt(v);
    }

    private static void writeFloats(DataOutputStream out, float[] a) throws IOException {
        for (float v : a) out.writeFloat(v);
    }

    private static void writeDoubles(DataOutputStream out, double[] a) throws IOException {
        for (double v : a) out.writeDouble(v);
    }

    private static int[] readInts(DataInputStream in, int len) throws IOException {
        int[] a = new int[len];
        for (int i = 0; i < len; i++) a[i] = in.readInt();
        return a;
    }

    private static float[] readFloats(DataInputStream in, int len) throws IOException {
        float[] a = new float[len];
        for (int i = 0; i < len; i++) a[i] = in.readFloat();
        return a;
    }

    private static double[] readDoubles(DataInputStream in, int len) throws IOException {
        double[] a = new double[len];
        for (int i = 0; i < len; i++) a[i] = in.readDouble();
        return a;
    }

    static boolean isAllowedForCars(JsonNode tags) {
        // Check the most specific applicable tag first.
        for (String key : List.of("motorcar", "motor_vehicle", "vehicle", "access")) {
            if (tags.has(key)) {
                String value = tags.get(key).asText()
                        .trim()
                        .toLowerCase(java.util.Locale.ROOT);

                // Conservative first version: only include explicitly permitted ways.
                return value.equals("yes")
                        || value.equals("permissive")
                        || value.equals("designated")
                        || value.equals("official");
            }
        }

        // No general access tag: keep the way for now.
        return true;
    }
}
