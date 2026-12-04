package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("integration")
class GeminiClientLiveTest {

    @Test
    void sendsARequestAndReadsTheResponse() {
        String key = System.getenv("GEMINI_API_KEY");
        assumeTrue(key != null && !key.isBlank(),
                "GEMINI_API_KEY is not set for this test");

        String model = System.getenv("GEMINI_MODEL");
        if (model == null || model.isBlank()) {
            model = "gemini-3.5-flash-lite";
        }

        GeminiRouteClient client = new GeminiRouteClient(key, model);

        var result = client.interpret(
                "Find a route from Indiranagar to Whitefield "
                        + "by shortest distance, avoiding highways.");

        if (result.intent().isPresent()) {
            RouteIntent intent = result.intent().get();
            System.out.println("Origin: " + intent.origin());
            System.out.println("Destination: " + intent.destination());
            System.out.println("Mode: " + intent.mode());
            System.out.println("Avoid highways: " + intent.avoidHighways());

            assertEquals("distance", intent.mode());
            assertTrue(intent.avoidHighways());
        } else {
            System.out.println("Model message: "
                    + result.message().orElse("(none)"));
            fail("The model did not suggest a route for this test request");
        }
    }
}