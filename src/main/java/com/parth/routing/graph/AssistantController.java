package com.parth.routing.graph;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class AssistantController {

    private static final Logger log = LoggerFactory.getLogger(AssistantController.class);

    private final GeminiRouteClient gemini;
    private final GeoapifyGeocoder geocoder;

    public AssistantController(
            GeminiRouteClient gemini,
            GeoapifyGeocoder geocoder) {
        this.gemini = gemini;
        this.geocoder = geocoder;
    }

    public record AssistantRequest(String message) {}

    public record AssistantResponse(
            String clarification,
            RouteIntent intent,
            List<GeoapifyGeocoder.PlaceCandidate> originCandidates,
            List<GeoapifyGeocoder.PlaceCandidate> destinationCandidates
    ) {}

    @PostMapping("/api/assistant/interpret")
    public AssistantResponse interpret(@RequestBody AssistantRequest request) {
        if (request.message() == null
                || request.message().isBlank()
                || request.message().length() > 1000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Message must contain 1 to 1000 characters");
        }

        final GeminiRouteResponseParser.ParsedResponse interpretation;

        try {
            interpretation = gemini.interpret(request.message());
        } catch (IllegalStateException e) {
            // Log only a fixed safe category, never the exception or request.
            log.warn("Route assistant: Gemini failed ({})", safeFailureCategory(e.getMessage()));
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Route interpretation is unavailable");
        }

        if (interpretation.intent().isEmpty()) {
            return new AssistantResponse(
                    interpretation.message().orElse(
                            "Could you clarify your route request?"),
                    null,
                    List.of(),
                    List.of()
            );
        }

        RouteIntent intent = interpretation.intent().orElseThrow();

        try {
            List<GeoapifyGeocoder.PlaceCandidate> origins =
                    geocoder.search(intent.origin());
            List<GeoapifyGeocoder.PlaceCandidate> destinations =
                    geocoder.search(intent.destination());

            return new AssistantResponse(
                    null,
                    intent,
                    origins,
                    destinations
            );
        } catch (IllegalStateException e) {
            log.warn("Route assistant: Geoapify failed ({})", safeFailureCategory(e.getMessage()));
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Place search is unavailable");
        }
    }
    // Never log raw exceptions: they might contain credentials or user data.
    static String safeFailureCategory(String message) {
        if (message == null) return "other";
        if (message.equals("Gemini API key is not configured")
                || message.equals("Geoapify API key is not configured")) return "key not configured";
        if (message.equals("Geocode search bounds are not configured")) return "bounds not configured";
        if (message.equals("Could not connect to Gemini")
                || message.equals("Could not connect to geocoding service")) return "connection or timeout";
        if (message.equals("Gemini request was interrupted")
                || message.equals("Geocoding request was interrupted")) return "interrupted";
        if (message.equals("Invalid Gemini response")
                || message.equals("Invalid geocoding response")) return "invalid response";
        if (message.matches("^(Gemini|Geocoding) request failed with HTTP [1-5][0-9]{2}$")) {
            return "provider HTTP " + message.substring(message.length() - 3);
        }
        return "other";
    }

}