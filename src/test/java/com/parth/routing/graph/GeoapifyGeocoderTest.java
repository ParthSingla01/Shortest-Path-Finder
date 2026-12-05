package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GeoapifyGeocoderTest {

    @Test
    void returnsCandidatesAndEncodesSearch() {
        AtomicReference<String> requestedUri = new AtomicReference<>();

        GeoapifyGeocoder geocoder = testGeocoder(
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
        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key", (uri, key) -> """
                        {"results": []}
                        """);

        assertTrue(geocoder.search("Unknown place").isEmpty());
    }

    @Test
    void skipsMalformedCandidates() {
        GeoapifyGeocoder geocoder = testGeocoder(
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
        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key", (uri, key) -> "{not-json");

        assertThrows(IllegalStateException.class,
                () -> geocoder.search("Indiranagar"));
    }

    @Test
    void missingKeyFailsBeforeSending() {
        GeoapifyGeocoder geocoder = testGeocoder(
                "", (uri, key) -> {
            fail("Should not send a request without a key");
            return "";
        });

        assertThrows(IllegalStateException.class,
                () -> geocoder.search("Indiranagar"));
    }

    @Test
    void rejectsInvalidQuery() {
        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key", (uri, key) -> "{\"results\":[]}");

        assertThrows(IllegalArgumentException.class,
                () -> geocoder.search("  "));
        assertThrows(IllegalArgumentException.class,
                () -> geocoder.search("a".repeat(121)));
    }

    private static GeoapifyGeocoder testGeocoder(
            String apiKey,
            GeoapifyGeocoder.Transport transport) {
        return new GeoapifyGeocoder(
                apiKey, "12.80,77.35,13.25,77.85", transport);
    }

    @Test
    void sendsHardFilterAndRejectsOutOfBoundsCandidates() {
        AtomicReference<String> requestedUri = new AtomicReference<>();

        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key",
                (uri, key) -> {
                    requestedUri.set(uri.toString());
                    return """
                        {
                          "results": [
                            {
                              "formatted": "Bengaluru result",
                              "lat": 12.978,
                              "lon": 77.638
                            },
                            {
                              "formatted": "Mumbai result",
                              "lat": 19.09,
                              "lon": 72.87
                            }
                          ]
                        }
                        """;
                });

        var results = geocoder.search("Airport");

        assertEquals(1, results.size());
        assertEquals("Bengaluru result", results.get(0).label());

        String decodedUri = java.net.URLDecoder.decode(
                requestedUri.get(), java.nio.charset.StandardCharsets.UTF_8);

        assertTrue(decodedUri.contains(
                "filter=countrycode:in|rect:77.35,12.8,77.85,13.25"));
        assertFalse(requestedUri.get().contains("test-key"));
    }

    @Test
    void missingBoundsFailsBeforeSending() {
        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
                "test-key", "", (uri, key) -> {
            fail("Should not send without configured bounds");
            return "";
        });

        assertThrows(IllegalStateException.class,
                () -> geocoder.search("Airport"));
    }

    @Test
    void invalidBoundsAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new GeoapifyGeocoder(
                        "test-key",
                        "13.25,77.35,12.80,77.85",
                        (uri, key) -> ""));
    }

    @Test
    void preservesValidProviderMatchMetadata() {
        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key",
                (uri, key) -> """
                    {
                      "results": [{
                        "formatted": "Terminal 1, Bengaluru area",
                        "lat": 13.2003265,
                        "lon": 77.7096708,
                        "result_type": "amenity",
                        "datasource": {"attribution": "© OpenStreetMap contributors"},
                        "rank": {
                          "confidence": 0.5,
                          "match_type": "full_match"
                        }
                      }]
                    }
                    """);

        var candidate = geocoder.search("Terminal 1").get(0);

        assertEquals("amenity", candidate.resultType());
        assertNotNull(candidate.confidence());
        assertEquals(0.5, candidate.confidence().doubleValue(), 0.000001);
        assertEquals("full_match", candidate.matchType());
        assertEquals("© OpenStreetMap contributors", candidate.sourceAttribution());
    }

    @Test
    void ignoresInvalidOptionalMetadataWithoutInventingValues() {
        GeoapifyGeocoder geocoder = testGeocoder(
                "test-key",
                (uri, key) -> """
                    {
                      "results": [{
                        "formatted": "Bengaluru result",
                        "lat": 12.978,
                        "lon": 77.638,
                        "result_type": "",
                        "rank": {
                          "confidence": 1.5,
                          "match_type": 123
                        }
                      }]
                    }
                    """);

        var candidate = geocoder.search("Place").get(0);

        assertNull(candidate.resultType());
        assertNull(candidate.confidence());
        assertNull(candidate.matchType());
        assertNull(candidate.sourceAttribution());
    }
}