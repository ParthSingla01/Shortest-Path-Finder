package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GeminiSafeDiagnosticTest {
    @Test
    void outputsOnlyFixedSafeLabels() {
        assertEquals("status=INVALID_ARGUMENT, category=key rejected",
                GeminiRouteClient.safeErrorDetail("""
                    {"error":{"status":"INVALID_ARGUMENT","message":"API key not valid. secret"}}
                    """));
        assertEquals("status=FAILED_PRECONDITION, category=location unsupported",
                GeminiRouteClient.safeErrorDetail("""
                    {"error":{"status":"FAILED_PRECONDITION","message":"User location is not supported for the API use."}}
                    """));
        assertEquals("status=FAILED_PRECONDITION, category=free tier region restriction",
                GeminiRouteClient.safeErrorDetail("""
                    {"error":{"status":"FAILED_PRECONDITION","message":"Gemini API free tier is not available in your country."}}
                    """));
        assertEquals("status=OTHER, category=unclassified",
                GeminiRouteClient.safeErrorDetail("""
                    {"error":{"status":"SECRET","message":"secret user message"}}
                    """));
        assertEquals("unclassified", GeminiRouteClient.safeErrorDetail("not JSON secret"));
        assertEquals("unclassified", GeminiRouteClient.safeErrorDetail(null));
    }
}
