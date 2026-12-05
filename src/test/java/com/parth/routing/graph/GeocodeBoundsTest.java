package com.parth.routing.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeocodeBoundsTest {

    @Test
    void parsesBoundsAndUsesGeoapifyLongitudeLatitudeOrder() {
        GeocodeBounds bounds = GeocodeBounds.parse(
                "12.80, 77.35, 13.25, 77.85");

        assertEquals(
                "countrycode:in|rect:77.35,12.8,77.85,13.25",
                bounds.geoapifyFilter());

        assertTrue(bounds.contains(12.978, 77.638));
        assertTrue(bounds.contains(13.1989, 77.7056));
        assertTrue(bounds.contains(12.80, 77.35)); // boundary
        assertFalse(bounds.contains(19.09, 72.87)); // Mumbai area
        assertFalse(bounds.contains(Double.NaN, 77.6));
    }

    @Test
    void rejectsMissingMalformedAndInvalidBounds() {
        for (String value : new String[]{
                "",
                "12.8,77.35,13.25",
                "12.8,77.35,13.25,",
                "NaN,77.35,13.25,77.85",
                "13.25,77.35,12.8,77.85",
                "12.8,77.85,13.25,77.35",
                "-91,77.35,13.25,77.85",
                "12.8,77.35,13.25,181"
        }) {
            assertThrows(IllegalArgumentException.class,
                    () -> GeocodeBounds.parse(value),
                    "Should reject: " + value);
        }

        assertThrows(IllegalArgumentException.class,
                () -> GeocodeBounds.parse(null));
    }

    @Test
    void supportsAnotherConfiguredAreaWithoutBangaloreConstants() {
        GeocodeBounds bounds = GeocodeBounds.parse(
                "22.4,88.2,22.7,88.5");

        assertTrue(bounds.contains(22.55, 88.35));
        assertFalse(bounds.contains(12.978, 77.638));
    }
}