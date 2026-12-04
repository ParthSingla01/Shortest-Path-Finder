package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class GeminiRouteCallParserTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesValidFunctionCall() {
        var call = mapper.readTree("""
                {
                  "name": "get_route",
                  "args": {
                    "origin": "Indiranagar",
                    "destination": "Whitefield",
                    "mode": "distance",
                    "avoidHighways": true
                  },
                  "id": "example-call"
                }
                """);

        RouteIntent intent = GeminiRouteCallParser.parse(call);

        assertEquals("Indiranagar", intent.origin());
        assertEquals("Whitefield", intent.destination());
        assertEquals("distance", intent.mode());
        assertTrue(intent.avoidHighways());
    }

    @Test
    void rejectsUnknownFunction() {
        var call = mapper.readTree("""
                {"name": "delete_route", "args": {}}
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteCallParser.parse(call));
    }

    @Test
    void rejectsMissingDestination() {
        var call = mapper.readTree("""
                {
                  "name": "get_route",
                  "args": {
                    "origin": "Indiranagar",
                    "mode": "distance",
                    "avoidHighways": true
                  }
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteCallParser.parse(call));
    }

    @Test
    void rejectsStringInsteadOfBoolean() {
        var call = mapper.readTree("""
                {
                  "name": "get_route",
                  "args": {
                    "origin": "Indiranagar",
                    "destination": "Whitefield",
                    "mode": "distance",
                    "avoidHighways": "true"
                  }
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteCallParser.parse(call));
    }

    @Test
    void rejectsUnsupportedMode() {
        var call = mapper.readTree("""
                {
                  "name": "get_route",
                  "args": {
                    "origin": "Indiranagar",
                    "destination": "Whitefield",
                    "mode": "fastest",
                    "avoidHighways": false
                  }
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteCallParser.parse(call));
    }
}