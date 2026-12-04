package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GeoapifyGeocoderTest {

    @Test
    void returnsCandidatesAndEncodesSearch() {
        AtomicReference<String> requestedUri = new AtomicReference<>();

        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key",
                (uri, key) -> {
                    assertEquals("test-key", key);
                    requestedUri.set(uri.toString());

                    return """
                            {
                              "results": [
                                {
                                  "formatted": "Indiranagar Metro Station, Bengaluru",
                                  "lat": 12.9782941,
                                  "lon": 77.6386519
                                },
                                {
                                  "formatted": "Another result, Bengaluru",
                                  "lat": 12.978,
                                  "lon": 77.639
                                }
                              ]
                            }
                            """;
                });

        var results = geocoder.search("Indiranagar & Metro");

        assertEquals(2, results.size());
        assertEquals("Indiranagar Metro Station, Bengaluru",
                results.get(0).label());
        assertEquals(12.9782941, results.get(0).lat(), 0.0000001);
        assertTrue(requestedUri.get().contains("Indiranagar+%26+Metro"));
        assertFalse(requestedUri.get().contains("test-key"));
    }

    @Test
    void returnsEmptyListWhenNoPlacesMatch() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key", (uri, key) -> """
                        {"results": []}
                        """);

        assertTrue(geocoder.search("Unknown place").isEmpty());
    }

    @Test
    void skipsMalformedCandidates() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key", (uri, key) -> """
                        {
                          "results": [
                            {"formatted": "Missing coordinates"},
                            {"formatted": "Invalid latitude", "lat": 100, "lon": 77}
                          ]
                        }
                        """);

        assertTrue(geocoder.search("Somewhere").isEmpty());
    }

    @Test
    void rejectsInvalidProviderResponse() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key", (uri, key) -> "{not-json");

        assertThrows(IllegalStateException.class,
                () -> geocoder.search("Indiranagar"));
    }

    @Test
    void missingKeyFailsBeforeSending() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "", (uri, key) -> {
            fail("Should not send a request without a key");
            return "";
        });

        assertThrows(IllegalStateException.class,
                () -> geocoder.search("Indiranagar"));
    }

    @Test
    void rejectsInvalidQuery() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key", (uri, key) -> "{\"results\":[]}");

        assertThrows(IllegalArgumentException.class,
                () -> geocoder.search("  "));
        assertThrows(IllegalArgumentException.class,
                () -> geocoder.search("a".repeat(121)));
    }
}