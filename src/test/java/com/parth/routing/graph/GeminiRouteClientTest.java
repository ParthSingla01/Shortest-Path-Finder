package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GeminiRouteClientTest {

    private static final String FUNCTION_RESPONSE = """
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
            """;

    @Test
    void buildsRequestAndParsesFunctionCall() {
        AtomicReference<String> sentBody = new AtomicReference<>();
        AtomicReference<String> sentUri = new AtomicReference<>();

        GeminiRouteClient client = new GeminiRouteClient(
                "test-key",
                "gemini-3.5-flash-lite",
                (uri, key, json) -> {
                    assertEquals("test-key", key);
                    sentUri.set(uri.toString());
                    sentBody.set(json);
                    return FUNCTION_RESPONSE;
                });

        RouteIntent intent = client.extractIntent(
                "Indiranagar to Whitefield avoiding highways").orElseThrow();

        assertEquals("Indiranagar", intent.origin());
        assertEquals("Whitefield", intent.destination());
        assertTrue(intent.avoidHighways());
        assertTrue(sentUri.get().endsWith(
                "/gemini-3.5-flash-lite:generateContent"));

        var body = new ObjectMapper().readTree(sentBody.get());
        assertEquals("get_route",
                body.path("tools").get(0)
                        .path("functionDeclarations").get(0)
                        .path("name").asString());

        assertEquals("Indiranagar to Whitefield avoiding highways",
                body.path("contents").get(0)
                        .path("parts").get(0)
                        .path("text").asString());
    }

    @Test
    void textOnlyResponseDoesNotProduceIntent() {
        GeminiRouteClient client = new GeminiRouteClient(
                "test-key", "gemini-3.5-flash-lite",
                (uri, key, json) -> """
                        {
                          "candidates": [{
                            "finishReason": "STOP",
                            "content": {
                              "parts": [{"text": "Where are you starting from?"}]
                            }
                          }]
                        }
                        """);

        assertTrue(client.extractIntent("Take me to Whitefield").isEmpty());
    }

    @Test
    void missingKeyFailsBeforeSending() {
        GeminiRouteClient client = new GeminiRouteClient(
                "", "gemini-3.5-flash-lite",
                (uri, key, json) -> {
                    fail("Should not send a request without a key");
                    return "";
                });

        assertThrows(IllegalStateException.class,
                () -> client.extractIntent("A to B"));
    }

    @Test
    void rejectsInvalidMessageAndModel() {
        GeminiRouteClient client = new GeminiRouteClient(
                "test-key", "gemini-3.5-flash-lite",
                (uri, key, json) -> FUNCTION_RESPONSE);

        assertThrows(IllegalArgumentException.class,
                () -> client.extractIntent(" "));
        assertThrows(IllegalArgumentException.class,
                () -> client.extractIntent("a".repeat(1001)));
        assertThrows(IllegalArgumentException.class,
                () -> new GeminiRouteClient("test-key", "../bad",
                        (uri, key, json) -> ""));
    }

    @Test
    void rejectsInvalidProviderResponse() {
        GeminiRouteClient client = new GeminiRouteClient(
                "test-key", "gemini-3.5-flash-lite",
                (uri, key, json) -> "{not-json");

        assertThrows(IllegalStateException.class,
                () -> client.extractIntent("A to B"));
    }

    @Test
    void preservesClarificationMessage() {
        GeminiRouteClient client = new GeminiRouteClient(
                "test-key", "gemini-3.5-flash-lite",
                (uri, key, json) -> """
                    {
                      "candidates": [{
                        "finishReason": "STOP",
                        "content": {
                          "parts": [
                            {"thought": true, "text": "Internal text"},
                            {"text": "Where are you starting from?"}
                          ]
                        }
                      }]
                    }
                    """);

        var result = client.interpret("Take me to Whitefield");

        assertTrue(result.intent().isEmpty());
        assertEquals("Where are you starting from?",
                result.message().orElseThrow());
    }
}