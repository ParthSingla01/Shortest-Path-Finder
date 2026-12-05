package com.parth.routing.graph;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class GeoapifyGeocoder {

    private static final String SEARCH_URL =
            "https://api.geoapify.com/v1/geocode/search";

    public record PlaceCandidate(
            String label,
            double lat,
            double lng,
            String resultType,
            Double confidence,
            String matchType,
            String sourceAttribution
    ) {
        // Preserve the existing constructors for callers that don't have metadata.
        public PlaceCandidate(String label, double lat, double lng) {
            this(label, lat, lng, null, null, null, null);
        }

        public PlaceCandidate(String label, double lat, double lng,
                              String resultType, Double confidence, String matchType) {
            this(label, lat, lng, resultType, confidence, matchType, null);
        }
    }


    @FunctionalInterface
    interface Transport {
        String get(URI uri, String apiKey);
    }

    private final String apiKey;
    private final GeocodeBounds bounds;
    private final Transport transport;
    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    public GeoapifyGeocoder(
            @Value("${GEOAPIFY_API_KEY:}") String apiKey,
            @Value("${ROUTING_SEARCH_BOUNDS:}") String configuredBounds) {
        this(apiKey, configuredBounds, new HttpTransport());
    }

    /**
     * Direct construction outside Spring. Bounds must be supplied through the
     * environment or assistant searches will be unavailable.
     */
    public GeoapifyGeocoder(String apiKey) {
        this(apiKey, System.getenv("ROUTING_SEARCH_BOUNDS"), new HttpTransport());
    }

    // Preserves the existing test-transport constructor signature.
    GeoapifyGeocoder(String apiKey, Transport transport) {
        this(apiKey, "", transport);
    }

    // Package-private constructor for tests.
    GeoapifyGeocoder(
            String apiKey,
            String configuredBounds,
            Transport transport) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.bounds = configuredBounds == null || configuredBounds.isBlank()
                ? null
                : GeocodeBounds.parse(configuredBounds);
        this.transport = transport;
    }

    public List<PlaceCandidate> search(String query) {
        if (query == null || query.isBlank() || query.length() > 120) {
            throw new IllegalArgumentException(
                    "Place name must contain 1 to 120 characters");
        }

        if (apiKey.isEmpty()) {
            throw new IllegalStateException(
                    "Geoapify API key is not configured");
        }

        if (bounds == null) {
            throw new IllegalStateException(
                    "Geocode search bounds are not configured");
        }

        String encodedQuery = URLEncoder.encode(
                query.trim(), StandardCharsets.UTF_8);

        String encodedFilter = URLEncoder.encode(
                bounds.geoapifyFilter(), StandardCharsets.UTF_8);

        String encodedBias = URLEncoder.encode(
                bounds.geoapifyBias(), StandardCharsets.UTF_8);

        URI uri = URI.create(SEARCH_URL
                + "?text=" + encodedQuery
                + "&filter=" + encodedFilter
                + "&bias=" + encodedBias
                + "&format=json&limit=5");

        String responseJson = transport.get(uri, apiKey);

        if (responseJson == null) {
            throw new IllegalStateException("Invalid geocoding response");
        }

        final JsonNode root;
        try {
            root = mapper.readTree(responseJson);
        } catch (JacksonException e) {
            throw new IllegalStateException("Invalid geocoding response");
        }

        JsonNode results = root.path("results");
        if (!results.isArray()) {
            throw new IllegalStateException("Invalid geocoding response");
        }

        List<PlaceCandidate> candidates = new ArrayList<>();

        for (JsonNode result : results) {
            JsonNode labelNode = result.path("formatted");
            JsonNode latNode = result.path("lat");
            JsonNode lngNode = result.path("lon");

            if (!labelNode.isString()
                    || !latNode.isNumber()
                    || !lngNode.isNumber()) {
                continue;
            }

            String label = labelNode.asString().trim();
            double lat = latNode.doubleValue();
            double lng = lngNode.doubleValue();

            if (label.isEmpty() || label.length() > 500
                    || !Double.isFinite(lat) || lat < -90 || lat > 90
                    || !Double.isFinite(lng) || lng < -180 || lng > 180
                    || !bounds.contains(lat, lng)) {
                continue;
            }

            JsonNode rank = result.path("rank");

            candidates.add(new PlaceCandidate(
                    label,
                    lat,
                    lng,
                    optionalText(result.path("result_type")),
                    optionalConfidence(rank.path("confidence")),
                    optionalText(rank.path("match_type")),
                    optionalAttribution(result.path("datasource").path("attribution"))
            ));
        }

        return List.copyOf(candidates);
    }

    private static String optionalText(JsonNode node) {
        if (!node.isString()) {
            return null;
        }

        String value = node.asString().trim();
        return value.isEmpty() || value.length() > 80 ? null : value;
    }

    private static String optionalAttribution(JsonNode node) {
        if (!node.isString()) return null;
        String value = node.asString().trim();
        return value.isEmpty() || value.length() > 500 ? null : value;
    }

    private static Double optionalConfidence(JsonNode node) {
        if (!node.isNumber()) {
            return null;
        }

        double value = node.doubleValue();
        return Double.isFinite(value) && value >= 0 && value <= 1
                ? value
                : null;
    }

    private static final class HttpTransport implements Transport {

        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        @Override
        public String get(URI uri, String apiKey) {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("x-api-key", apiKey)
                    .GET()
                    .build();

            try {
                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    throw new IllegalStateException(
                            "Geocoding request failed with HTTP "
                                    + response.statusCode());
                }

                return response.body();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(
                        "Geocoding request was interrupted");
            } catch (IOException e) {
                throw new IllegalStateException(
                        "Could not connect to geocoding service");
            }
        }
    }
}