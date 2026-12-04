package com.parth.routing.graph;

import java.util.Locale;

/**
 * Validated route request extracted from a natural-language message.
 * Place names still need to be resolved to coordinates.
 */
public record RouteIntent(
        String origin,
        String destination,
        String mode,
        boolean avoidHighways
) {
    public RouteIntent {
        origin = validatePlace(origin, "origin");
        destination = validatePlace(destination, "destination");

        if (mode == null) {
            throw new IllegalArgumentException("Mode is required");
        }

        mode = mode.trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("distance") && !mode.equals("time")) {
            throw new IllegalArgumentException(
                    "Mode must be distance or time");
        }
    }

    private static String validatePlace(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }

        String cleaned = value.trim();
        if (cleaned.length() > 120) {
            throw new IllegalArgumentException(name + " is too long");
        }

        return cleaned;
    }
}