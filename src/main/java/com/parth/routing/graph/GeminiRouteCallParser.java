package com.parth.routing.graph;

import tools.jackson.databind.JsonNode;

/**
 * Parses the functionCall object from a Gemini generateContent response.
 */
public final class GeminiRouteCallParser {

    private GeminiRouteCallParser() {}

    public static RouteIntent parse(JsonNode functionCall) {
        if (functionCall == null || !functionCall.isObject()) {
            throw new IllegalArgumentException("Function call must be an object");
        }

        JsonNode name = functionCall.path("name");
        if (!name.isString() || !"get_route".equals(name.asString())) {
            throw new IllegalArgumentException("Expected get_route function");
        }

        JsonNode args = functionCall.path("args");
        if (!args.isObject()) {
            throw new IllegalArgumentException("Function arguments are required");
        }

        String origin = requiredString(args, "origin");
        String destination = requiredString(args, "destination");
        String mode = requiredString(args, "mode");

        JsonNode avoidHighways = args.path("avoidHighways");
        if (!avoidHighways.isBoolean()) {
            throw new IllegalArgumentException(
                    "avoidHighways must be a boolean");
        }

        return new RouteIntent(
                origin,
                destination,
                mode,
                avoidHighways.booleanValue()
        );
    }

    private static String requiredString(JsonNode args, String field) {
        JsonNode value = args.path(field);

        if (!value.isString()) {
            throw new IllegalArgumentException(
                    field + " must be a string");
        }

        return value.asString();
    }
}