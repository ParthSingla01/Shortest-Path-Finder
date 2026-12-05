package com.parth.routing.graph;

/**
 * A configured rectangular place-search area.
 *
 * Input order: south, west, north, east.
 * This is a search restriction, not proof of road-graph coverage.
 */
record GeocodeBounds(double south, double west, double north, double east) {

    GeocodeBounds {
        if (!Double.isFinite(south)
                || !Double.isFinite(west)
                || !Double.isFinite(north)
                || !Double.isFinite(east)
                || south < -90 || north > 90 || south >= north
                || west < -180 || east > 180 || west >= east) {
            throw new IllegalArgumentException("Invalid geocode bounds");
        }
    }

    static GeocodeBounds parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Geocode bounds are required");
        }

        String[] parts = value.split(",", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException(
                    "Expected south,west,north,east");
        }

        try {
            return new GeocodeBounds(
                    Double.parseDouble(parts[0].trim()),
                    Double.parseDouble(parts[1].trim()),
                    Double.parseDouble(parts[2].trim()),
                    Double.parseDouble(parts[3].trim())
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Geocode bounds must be numbers", e);
        }
    }

    boolean contains(double lat, double lon) {
        return Double.isFinite(lat)
                && Double.isFinite(lon)
                && lat >= south && lat <= north
                && lon >= west && lon <= east;
    }

    String geoapifyFilter() {
        // Geoapify expects longitude before latitude.
        return "countrycode:in|rect:"
                + west + "," + south + "," + east + "," + north;
    }

    String geoapifyBias() {
        double centerLon = (west + east) / 2.0;
        double centerLat = (south + north) / 2.0;
        return "proximity:" + centerLon + "," + centerLat;
    }
}