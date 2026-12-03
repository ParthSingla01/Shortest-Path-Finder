package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphLoaderAccessTest {

    @TempDir
    Path tempDir;

    private RoadGraph loadWay(String tagsJson) throws Exception {
        String json = """
                {
                  "elements": [{
                    "type": "way",
                    "nodes": [1, 2],
                    "geometry": [
                      {"lat": 12.97, "lon": 77.60},
                      {"lat": 12.98, "lon": 77.60}
                    ],
                    "tags": %s
                  }]
                }
                """.formatted(tagsJson);

        Path file = tempDir.resolve("way.json");
        Files.writeString(file, json);
        return GraphLoader.load(file);
    }

    @Test
    void keepsRoadWithoutAccessTag() throws Exception {
        assertEquals(2, loadWay("""
                {"highway": "residential"}
                """).edgeCount);
    }

    @Test
    void excludesPrivateRoad() throws Exception {
        assertEquals(0, loadWay("""
                {"highway": "residential", "access": "private"}
                """).edgeCount);
    }

    @Test
    void excludesRoadClosedToMotorVehicles() throws Exception {
        assertEquals(0, loadWay("""
                {"highway": "residential", "motor_vehicle": "no"}
                """).edgeCount);
    }

    @Test
    void specificPermissionOverridesGeneralRestriction() throws Exception {
        assertEquals(2, loadWay("""
                {"highway": "residential",
                 "access": "private", "motor_vehicle": "yes"}
                """).edgeCount);
    }

    @Test
    void excludesDestinationOnlyAccessForNow() throws Exception {
        assertEquals(0, loadWay("""
                {"highway": "residential", "access": "destination"}
                """).edgeCount);
    }
}