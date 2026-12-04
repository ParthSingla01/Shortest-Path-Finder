package com.parth.routing.graph;

import tools.jackson.databind.JsonNode;

import java.util.Optional;

/**
 * Extracts at most one route intent from a Gemini generateContent response.
 */
public final class GeminiRouteResponseParser {

    private GeminiRouteResponseParser() {}

    public record ParsedResponse(
            Optional<RouteIntent> intent,
            Optional<String> message
    ) {}

    public static Optional<RouteIntent> parse(JsonNode response) {
        if (response == null || !response.isObject()) {
            throw new IllegalArgumentException("Invalid Gemini response");
        }

        JsonNode candidates = response.path("candidates");
        if (!candidates.isArray() || candidates.size() != 1) {
            throw new IllegalArgumentException(
                    "Expected one Gemini response candidate");
        }

        JsonNode candidate = candidates.get(0);
        JsonNode finishReason = candidate.path("finishReason");

        if (!finishReason.isMissingNode()
                && (!finishReason.isString()
                || !"STOP".equals(finishReason.asString()))) {
            throw new IllegalArgumentException(
                    "Gemini response was not completed normally");
        }

        JsonNode parts = candidate.path("content").path("parts");
        if (!parts.isArray()) {
            throw new IllegalArgumentException(
                    "Gemini response has no content parts");
        }

        JsonNode functionCall = null;

        for (JsonNode part : parts) {
            if (!part.isObject()) {
                throw new IllegalArgumentException("Invalid response part");
            }

            if (part.has("functionCall")) {
                if (functionCall != null) {
                    throw new IllegalArgumentException(
                            "Multiple function calls are not supported");
                }
                functionCall = part.get("functionCall");

                if (functionCall == null || functionCall.isNull()) {
                    throw new IllegalArgumentException("Invalid function call");
                }
            }
        }

        if (functionCall == null) {
            // The model may have returned text, for example a clarification.
            return Optional.empty();
        }

        return Optional.of(GeminiRouteCallParser.parse(functionCall));
    }

    public static ParsedResponse parseDetailed(JsonNode response) {
        // Reuse the existing checks for candidate, finish reason and tool calls.
        Optional<RouteIntent> intent = parse(response);

        if (intent.isPresent()) {
            return new ParsedResponse(intent, Optional.empty());
        }

        JsonNode parts = response.path("candidates").get(0)
                .path("content").path("parts");

        StringBuilder message = new StringBuilder();

        for (JsonNode part : parts) {
            // Don't display model thinking parts as user-facing text.
            JsonNode thought = part.path("thought");
            if (thought.isBoolean() && thought.booleanValue()) {
                continue;
            }

            JsonNode text = part.path("text");
            if (text.isString() && !text.asString().isBlank()) {
                if (!message.isEmpty()) {
                    message.append("\n");
                }
                message.append(text.asString().trim());
            }
        }

        if (message.length() > 2000) {
            throw new IllegalArgumentException("Gemini message is too long");
        }

        String displayMessage = message.isEmpty()
                ? "Could you clarify your route request?"
                : message.toString();

        return new ParsedResponse(
                Optional.empty(),
                Optional.of(displayMessage)
        );
    }
}