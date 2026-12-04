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

    public record PlaceCandidate(String label, double lat, double lng) {}

    @FunctionalInterface
    interface Transport {
        String get(URI uri, String apiKey);
    }

    private final String apiKey;
    private final Transport transport;
    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    public GeoapifyGeocoder(
            @Value("${GEOAPIFY_API_KEY:}") String apiKey) {
        this(apiKey, new HttpTransport());
    }

    // Package-private constructor for unit tests.
    GeoapifyGeocoder(String apiKey, Transport transport) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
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

        String encodedQuery = URLEncoder.encode(
                query.trim(), StandardCharsets.UTF_8);

        // Limit results to India and prefer locations near central Bangalore.
        // This bias does not guarantee the result is inside the road graph.
        URI uri = URI.create(SEARCH_URL
                + "?text=" + encodedQuery
                + "&filter=countrycode%3Ain"
                + "&bias=proximity%3A77.5946%2C12.9716"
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
                    || !Double.isFinite(lng) || lng < -180 || lng > 180) {
                continue;
            }

            candidates.add(new PlaceCandidate(label, lat, lng));
        }

        return List.copyOf(candidates);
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