package com.parth.routing.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Component
public class GeminiRouteClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiRouteClient.class);

    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    private static final String INSTRUCTIONS = """
            You help prepare route requests for a Bangalore routing application.
            Use get_route only when the user has supplied an origin and destination
            and the request can be represented by the tool parameters.
            If a place, intent, or requested restriction is unclear, or a requested
            restriction cannot be represented by the tool, ask for clarification
            instead of calling the tool.
            If the user does not specify a preference, use distance and do not
            avoid highways. Use time for fastest or quickest routes.
            Do not invent coordinates or calculate routes yourself.
            """;

    private final String apiKey;
    private final String model;
    private final Transport transport;
    private final ObjectMapper mapper = new ObjectMapper();

    @FunctionalInterface
    interface Transport {
        String post(URI uri, String apiKey, String json);
    }

    @Autowired
    public GeminiRouteClient(
            @Value("${GEMINI_API_KEY:}") String apiKey,
            @Value("${GEMINI_MODEL:gemini-3.5-flash-lite}") String model) {
        this(apiKey, model, new HttpTransport());
    }

    // Package-private constructor for tests.
    GeminiRouteClient(String apiKey, String model, Transport transport) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();

        if (model == null || !model.matches("[a-zA-Z0-9][a-zA-Z0-9._-]{0,99}")) {
            throw new IllegalArgumentException("Invalid Gemini model name");
        }

        this.model = model;
        this.transport = transport;
    }

    /**
     * Returns an intent when Gemini suggests a valid function call.
     * An empty result means no function call was returned.
     */
    /**
     * Compatibility method for callers that only need the intent.
     */
    public Optional<RouteIntent> extractIntent(String message) {
        return interpret(message).intent();
    }

    /**
     * Returns either a route intent or a message for the user.
     */
    public GeminiRouteResponseParser.ParsedResponse interpret(String message) {
        if (message == null || message.isBlank() || message.length() > 1000) {
            throw new IllegalArgumentException(
                    "Message must contain 1 to 1000 characters");
        }

        if (apiKey.isEmpty()) {
            throw new IllegalStateException("Gemini API key is not configured");
        }

        String requestJson = buildRequest(message);
        URI uri = URI.create(BASE_URL + model + ":generateContent");

        String responseJson = transport.post(uri, apiKey, requestJson);

        try {
            return GeminiRouteResponseParser.parseDetailed(
                    mapper.readTree(responseJson));
        } catch (JacksonException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid Gemini response");
        }
    }

    private String buildRequest(String message) {
        Map<String, Object> properties = Map.of(
                "origin", Map.of("type", "STRING"),
                "destination", Map.of("type", "STRING"),
                "mode", Map.of(
                        "type", "STRING",
                        "enum", List.of("distance", "time")),
                "avoidHighways", Map.of("type", "BOOLEAN")
        );

        Map<String, Object> function = Map.of(
                "name", "get_route",
                "description", "Request a route between two Bangalore places.",
                "parameters", Map.of(
                        "type", "OBJECT",
                        "properties", properties,
                        "required", List.of(
                                "origin", "destination", "mode", "avoidHighways"))
        );

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of(
                        "parts", List.of(Map.of("text", INSTRUCTIONS))),
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", message)))),
                "tools", List.of(Map.of(
                        "functionDeclarations", List.of(function)))
        );

        return mapper.writeValueAsString(body);
    }

    // Provider response is untrusted. Return only fixed labels, never raw text.
    static String safeErrorDetail(String body) {
        if (body == null || body.length() > 65_536) return "unclassified";
        try {
            JsonNode error = new ObjectMapper().readTree(body).path("error");
            String status = switch (error.path("status").asString("")) {
                case "INVALID_ARGUMENT" -> "INVALID_ARGUMENT";
                case "FAILED_PRECONDITION" -> "FAILED_PRECONDITION";
                case "PERMISSION_DENIED" -> "PERMISSION_DENIED";
                case "RESOURCE_EXHAUSTED" -> "RESOURCE_EXHAUSTED";
                case "NOT_FOUND" -> "NOT_FOUND";
                default -> "OTHER";
            };
            String message = error.path("message").asString("").toLowerCase(Locale.ROOT);
            String category = "unclassified";
            if (message.contains("api key") && (message.contains("not valid")
                    || message.contains("invalid") || message.contains("expired")
                    || message.contains("not found") || message.contains("leaked"))) {
                category = "key rejected";
            } else if (message.contains("location") && message.contains("not supported")) {
                category = "location unsupported";
            } else if (message.contains("free tier") && (message.contains("country")
                    || message.contains("region"))) {
                category = "free tier region restriction";
            } else if (message.contains("free tier") && message.contains("not available")) {
                category = "free tier unavailable";
            }
            return "status=" + status + ", category=" + category;
        } catch (JacksonException | IllegalArgumentException e) {
            return "unclassified";
        }
    }

    private static final class HttpTransport implements Transport {

        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        @Override
        public String post(URI uri, String apiKey, String json) {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            try {
                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    log.warn("Gemini diagnostic: {}", safeErrorDetail(response.body()));
                    throw new IllegalStateException(
                            "Gemini request failed with HTTP "
                                    + response.statusCode());
                }

                return response.body();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Gemini request was interrupted");
            } catch (IOException e) {
                throw new IllegalStateException("Could not connect to Gemini");
            }
        }
    }
}