package com.parth.routing.graph;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("integration")
class GeoapifyGeocoderLiveTest {

    @Test
    void searchesForPublicBangaloreLandmark() {
        String key = System.getenv("GEOAPIFY_API_KEY");

        assumeTrue(key != null && !key.isBlank(),
                "GEOAPIFY_API_KEY is not set for this test");

        GeoapifyGeocoder geocoder = new GeoapifyGeocoder(
        key, "12.80,77.35,13.25,77.85");
        var candidates = geocoder.search("Indiranagar Metro Station, Bengaluru");

        assertFalse(candidates.isEmpty(),
                "The service returned no candidates for this query");

        for (var candidate : candidates) {
            System.out.printf("%s — %.7f, %.7f%n",
                    candidate.label(), candidate.lat(), candidate.lng());
        }
    }
}