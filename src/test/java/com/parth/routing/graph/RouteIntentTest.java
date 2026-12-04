package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteIntentTest {

    @Test
    void acceptsAndNormalizesValidRequest() {
        RouteIntent intent = new RouteIntent(
                " Indiranagar ", " Whitefield ", " DISTANCE ", true);

        assertEquals("Indiranagar", intent.origin());
        assertEquals("Whitefield", intent.destination());
        assertEquals("distance", intent.mode());
        assertTrue(intent.avoidHighways());
    }

    @Test
    void acceptsTimeMode() {
        RouteIntent intent =
                new RouteIntent("Majestic", "Indiranagar", "time", false);

        assertEquals("time", intent.mode());
        assertFalse(intent.avoidHighways());
    }

    @Test
    void rejectsMissingPlaces() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteIntent(null, "Whitefield", "distance", false));
        assertThrows(IllegalArgumentException.class,
                () -> new RouteIntent("Indiranagar", "  ", "distance", false));
    }

    @Test
    void rejectsLongPlaceName() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteIntent("a".repeat(121), "Whitefield",
                        "distance", false));
    }

    @Test
    void rejectsUnknownOrMissingMode() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteIntent("A", "B", "fastest", false));
        assertThrows(IllegalArgumentException.class,
                () -> new RouteIntent("A", "B", null, false));
    }
}