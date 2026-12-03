package com.parth.routing.graph;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RouteController.class)
class RouteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RouteController controller;

    @BeforeEach
    void setUp() {
        // Directed graph:
        // 0 --2--> 1 --3--> 2
        // 0 --------10----> 2
        RoadGraph graph = new RoadGraph(
                3, 3,
                new int[]{0, 2, 3, 3},
                new int[]{1, 2, 2},
                new float[]{2, 10, 3},
                new float[]{2, 10, 3},
                new double[]{12.970, 12.971, 12.972},
                new double[]{77.600, 77.600, 77.600}
        );

        // Inject the fixture into the controller's cached graph for this test.
        ReflectionTestUtils.setField(controller, "graph", graph);
    }

    @Test
    void returnsShortestRoute() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(5.0))
                .andExpect(jsonPath("$.path.length()").value(3))
                .andExpect(jsonPath("$.path[1].lat").value(12.971));
    }

    @Test
    void returnsNotFoundForUnreachableDestination() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.972")
                        .param("startLng", "77.600")
                        .param("endLat", "12.970")
                        .param("endLng", "77.600"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidCoordinates() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "91")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsPointFarFromGraph() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "20")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMissingParameter() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972"))
                .andExpect(status().isBadRequest());
    }
}