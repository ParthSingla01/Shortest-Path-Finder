package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AssistantFailureLoggingTest {
    @Test
    void categorizesOnlyKnownSafeMessages() {
        assertEquals("provider HTTP 429", AssistantController.safeFailureCategory("Gemini request failed with HTTP 429"));
        assertEquals("provider HTTP 403", AssistantController.safeFailureCategory("Geocoding request failed with HTTP 403"));
        assertEquals("key not configured", AssistantController.safeFailureCategory("Gemini API key is not configured"));
        assertEquals("connection or timeout", AssistantController.safeFailureCategory("Could not connect to Gemini"));
        assertEquals("bounds not configured", AssistantController.safeFailureCategory("Geocode search bounds are not configured"));
        assertEquals("other", AssistantController.safeFailureCategory(null));
        assertEquals("other", AssistantController.safeFailureCategory("Gemini request failed with HTTP 429 key=secret"));
        assertEquals("other", AssistantController.safeFailureCategory("key=secret and user prompt"));
    }
}
