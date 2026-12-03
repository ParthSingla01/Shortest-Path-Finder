package com.parth.routing.graph;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

@org.junit.jupiter.api.Tag("integration")
class GraphDataDiagnosticsTest {

    @Test
    void countsRoadLinksInDownloadedData() throws Exception {
        Path file = Path.of("data/bangalore.json");
        assertTrue(Files.exists(file), "data/bangalore.json is missing");

        JsonNode elements = new ObjectMapper().readTree(file.toFile())
                .path("elements");
        assertTrue(elements.isArray(), "Expected an Overpass elements array");

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("motorway_link", 0);
        counts.put("trunk_link", 0);
        counts.put("primary_link", 0);
        counts.put("secondary_link", 0);
        counts.put("tertiary_link", 0);

        for (JsonNode element : elements) {
            if (!"way".equals(element.path("type").asText())) {
                continue;
            }

            String highway = element.path("tags").path("highway").asText();
            if (counts.containsKey(highway)) {
                counts.put(highway, counts.get(highway) + 1);
            }
        }

        counts.forEach((type, count) ->
                System.out.printf("%s: %,d ways%n", type, count));
    }
}