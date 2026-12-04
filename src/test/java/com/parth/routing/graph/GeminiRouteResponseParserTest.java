package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class GeminiRouteResponseParserTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void extractsRouteIntent() {
        var response = mapper.readTree("""
                {
                  "candidates": [{
                    "finishReason": "STOP",
                    "content": {
                      "parts": [{
                        "functionCall": {
                          "name": "get_route",
                          "args": {
                            "origin": "Indiranagar",
                            "destination": "Whitefield",
                            "mode": "distance",
                            "avoidHighways": true
                          }
                        }
                      }]
                    }
                  }]
                }
                """);

        RouteIntent intent =
                GeminiRouteResponseParser.parse(response).orElseThrow();

        assertEquals("Indiranagar", intent.origin());
        assertEquals("Whitefield", intent.destination());
        assertEquals("distance", intent.mode());
        assertTrue(intent.avoidHighways());
    }

    @Test
    void textResponseDoesNotProduceRoute() {
        var response = mapper.readTree("""
                {
                  "candidates": [{
                    "finishReason": "STOP",
                    "content": {
                      "parts": [{"text": "Where are you starting from?"}]
                    }
                  }]
                }
                """);

        assertTrue(GeminiRouteResponseParser.parse(response).isEmpty());
    }

    @Test
    void rejectsMissingCandidate() {
        var response = mapper.readTree("""
                {"candidates": []}
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteResponseParser.parse(response));
    }

    @Test
    void rejectsIncompleteResponse() {
        var response = mapper.readTree("""
                {
                  "candidates": [{
                    "finishReason": "MAX_TOKENS",
                    "content": {"parts": []}
                  }]
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteResponseParser.parse(response));
    }

    @Test
    void rejectsMultipleFunctionCalls() {
        var response = mapper.readTree("""
                {
                  "candidates": [{
                    "finishReason": "STOP",
                    "content": {
                      "parts": [
                        {"functionCall": {"name": "get_route"}},
                        {"functionCall": {"name": "get_route"}}
                      ]
                    }
                  }]
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteResponseParser.parse(response));
    }

    @Test
    void rejectsUnknownFunction() {
        var response = mapper.readTree("""
                {
                  "candidates": [{
                    "finishReason": "STOP",
                    "content": {
                      "parts": [{
                        "functionCall": {
                          "name": "unknown",
                          "args": {}
                        }
                      }]
                    }
                  }]
                }
                """);

        assertThrows(IllegalArgumentException.class,
                () -> GeminiRouteResponseParser.parse(response));
    }
}