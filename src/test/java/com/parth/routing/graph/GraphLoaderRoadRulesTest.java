package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphLoaderRoadRulesTest {

    @Test
    void includesLinksAndHandlesRoundabouts(@TempDir Path tempDir) throws Exception {
        String json = """
                {
                  "elements": [
                    {
                      "type": "way",
                      "nodes": [1, 2],
                      "geometry": [
                        {"lat": 12.0, "lon": 77.0},
                        {"lat": 12.0, "lon": 77.1}
                      ],
                      "tags": {"highway": "motorway_link", "oneway": "yes"}
                    },
                    {
                      "type": "way",
                      "nodes": [3, 4],
                      "geometry": [
                        {"lat": 12.1, "lon": 77.0},
                        {"lat": 12.1, "lon": 77.1}
                      ],
                      "tags": {"highway": "primary", "junction": "roundabout"}
                    },
                    {
                      "type": "way",
                      "nodes": [5, 6],
                      "geometry": [
                        {"lat": 12.2, "lon": 77.0},
                        {"lat": 12.2, "lon": 77.1}
                      ],
                      "tags": {
                        "highway": "tertiary",
                        "junction": "roundabout",
                        "oneway": "no"
                      }
                    }
                  ]
                }
                """;

        Path file = tempDir.resolve("roads.json");
        Files.writeString(file, json);

        RoadGraph graph = GraphLoader.load(file);

        assertEquals(6, graph.nodeCount);
        assertEquals(4, graph.edgeCount);

        // Link: 0 -> 1; roundabout: 2 -> 3;
        // explicit oneway=no: 4 -> 5 and 5 -> 4.
        assertArrayEquals(new int[]{0, 1, 1, 2, 2, 3, 4}, graph.head);
        assertArrayEquals(new int[]{1, 3, 5, 4}, graph.to);
    }
}