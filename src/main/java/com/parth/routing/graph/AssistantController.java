package com.parth.routing.graph;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class AssistantController {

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
            // Don't expose API keys or provider response bodies.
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
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Place search is unavailable");
        }
    }
}