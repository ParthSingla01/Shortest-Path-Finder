package com.parth.routing.graph;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@WebMvcTest(RouteController.class)
class RouteControllerTest {

    @MockitoBean
    private RouteCache routeCache;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RouteController controller;

    @BeforeEach
    void setUp() {
        when(routeCache.get(anyString(), anyInt(), anyInt(), anyInt()))
                .thenReturn(Optional.empty());
        // Directed graph:
        // 0 --120--> 1 --120--> 2
        // 0 ---------300-------> 2
        RoadGraph graph = new RoadGraph(
                3, 3,
                new int[]{0, 2, 3, 3},
                new int[]{1, 2, 2},
                new float[]{120, 300, 120}, // distances
                new float[]{2, 10, 3},      // times; not used in these tests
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
                .andExpect(jsonPath("$.distanceMeters").value(240.0))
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

    @Test
    void returnsShortestRouteUsingBidirectionalDijkstra() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("algorithm", "bidirectional"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(240.0))
                .andExpect(jsonPath("$.path.length()").value(3));
    }

    @Test
    void bidirectionalRespectsDirectedEdges() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.972")
                        .param("startLng", "77.600")
                        .param("endLat", "12.970")
                        .param("endLng", "77.600")
                        .param("algorithm", "bidirectional"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsShortestRouteUsingAStar() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("algorithm", "astar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(240.0))
                .andExpect(jsonPath("$.path.length()").value(3));
    }

    @Test
    void rejectsUnknownAlgorithm() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("algorithm", "unknown"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsEstimatedTimeWithDijkstra() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("mode", "time")
                        .param("algorithm", "dijkstra"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTimeSeconds").value(5.0))
                .andExpect(jsonPath("$.path.length()").value(3));
    }

    @Test
    void returnsTimeUsingAStar() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("mode", "time")
                        .param("algorithm", "astar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTimeSeconds").value(5.0));
    }

    @Test
    void returnsTimeUsingBidirectionalDijkstra() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("mode", "time")
                        .param("algorithm", "bidirectional"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedTimeSeconds").value(5.0));
    }

    @Test
    void rejectsUnknownMode() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600")
                        .param("mode", "unknown"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rebuildsSnapIndexWhenGraphChanges() throws Exception {
        // First request builds the index for the graph from setUp().
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(240.0));

        RoadGraph replacement = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{99},
                new float[]{10},
                new double[]{12.970, 12.972},
                new double[]{77.600, 77.600}
        );

        ReflectionTestUtils.setField(controller, "graph", replacement);

        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(99.0));
    }

    private MockHttpServletRequestBuilder routeRequest(
            String algorithm, String mode, String avoidHighways) {

        return get("/api/route")
                .param("startLat", "12.970")
                .param("startLng", "77.600")
                .param("endLat", "12.972")
                .param("endLng", "77.600")
                .param("algorithm", algorithm)
                .param("mode", mode)
                .param("avoidHighways", avoidHighways);
    }

    @Test
    void rejectsAvoidanceWhenLoadedGraphHasNoFlags() throws Exception {
        // The graph from setUp() uses the legacy constructor: flags are unknown.
        mockMvc.perform(routeRequest("dijkstra", "distance", "true"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void avoidHighwaysWorksForAllAlgorithmsAndModes() throws Exception {
        // 0 -> 1 -> 2: 240 m, 5 s; first edge is a highway.
        // 0 -> 2:      300 m, 10 s; local road.
        RoadGraph classified = new RoadGraph(
                3, 3,
                new int[]{0, 2, 3, 3},
                new int[]{1, 2, 2},
                new float[]{120, 300, 120},
                new float[]{2, 10, 3},
                new double[]{12.970, 12.971, 12.972},
                new double[]{77.600, 77.600, 77.600},
                new byte[]{RoadGraph.FLAG_HIGHWAY, 0, 0}
        );

        ReflectionTestUtils.setField(controller, "graph", classified);

        for (String algorithm : new String[]{"dijkstra", "astar", "bidirectional"}) {
            mockMvc.perform(routeRequest(algorithm, "distance", "false"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.distanceMeters").value(240.0))
                    .andExpect(jsonPath("$.path.length()").value(3));

            mockMvc.perform(routeRequest(algorithm, "distance", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.distanceMeters").value(300.0))
                    .andExpect(jsonPath("$.path.length()").value(2));

            mockMvc.perform(routeRequest(algorithm, "time", "false"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estimatedTimeSeconds").value(5.0))
                    .andExpect(jsonPath("$.path.length()").value(3));

            mockMvc.perform(routeRequest(algorithm, "time", "true"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estimatedTimeSeconds").value(10.0))
                    .andExpect(jsonPath("$.path.length()").value(2));
        }
    }

    @Test
    void returnsNotFoundWhenAvoidingHighwaysLeavesNoRoute() throws Exception {
        RoadGraph highwayOnly = new RoadGraph(
                2, 1,
                new int[]{0, 1, 1},
                new int[]{1},
                new float[]{300},
                new float[]{10},
                new double[]{12.970, 12.972},
                new double[]{77.600, 77.600},
                new byte[]{RoadGraph.FLAG_HIGHWAY}
        );

        ReflectionTestUtils.setField(controller, "graph", highwayOnly);

        for (String algorithm : new String[]{"dijkstra", "astar", "bidirectional"}) {
            mockMvc.perform(routeRequest(algorithm, "distance", "true"))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void rejectsInvalidAvoidHighwaysValue() throws Exception {
        mockMvc.perform(routeRequest("dijkstra", "distance", "not-a-boolean"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cacheHitKeepsSnapDistancesSpecificToEachRequest() throws Exception {
        // The fixture graph in setUp() has nodes 0, 1, and 2.
        RouteCache.CachedRoute cached =
                new RouteCache.CachedRoute(123.0, List.of(0, 2));

        when(routeCache.get(anyString(), eq(0), eq(2), eq(3)))
                .thenReturn(Optional.of(cached));

        // Exact node coordinates: snap distances are zero.
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(123.0))
                .andExpect(jsonPath("$.startSnapDistanceMeters").value(0.0));

        // Slightly different clicks snap to the same nodes.
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.97001")
                        .param("startLng", "77.600")
                        .param("endLat", "12.97201")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanceMeters").value(123.0))
                .andExpect(jsonPath("$.startSnapDistanceMeters",
                        greaterThan(0.0)));

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);

        verify(routeCache, times(2))
                .get(keys.capture(), eq(0), eq(2), eq(3));

        assertEquals(keys.getAllValues().get(0), keys.getAllValues().get(1));

        // A cache hit should not write the route again.
        verify(routeCache, never())
                .put(anyString(), any(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void reportsStartWhenOnlyStartIsTooFar() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "20")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SNAP_TOO_FAR"))
                .andExpect(jsonPath("$.startTooFar").value(true))
                .andExpect(jsonPath("$.endTooFar").value(false));

        verify(routeCache, never())
                .get(anyString(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void reportsDestinationWhenOnlyDestinationIsTooFar() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.970")
                        .param("startLng", "77.600")
                        .param("endLat", "20")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SNAP_TOO_FAR"))
                .andExpect(jsonPath("$.startTooFar").value(false))
                .andExpect(jsonPath("$.endTooFar").value(true));

        verify(routeCache, never())
                .get(anyString(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void reportsBothEndpointsWhenBothAreTooFar() throws Exception {
        mockMvc.perform(get("/api/route")
                        .param("startLat", "20")
                        .param("startLng", "77.600")
                        .param("endLat", "21")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SNAP_TOO_FAR"))
                .andExpect(jsonPath("$.startTooFar").value(true))
                .andExpect(jsonPath("$.endTooFar").value(true));

        verify(routeCache, never())
                .get(anyString(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void acceptsStartJustUnderSnapLimit() throws Exception {
        // Approximately 1.98 km south of fixture node 0.
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.9522")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startSnapDistanceMeters",
                        greaterThan(1900.0)));
    }

    @Test
    void rejectsStartJustOverSnapLimit() throws Exception {
        // Approximately 2.02 km south of fixture node 0.
        mockMvc.perform(get("/api/route")
                        .param("startLat", "12.9518")
                        .param("startLng", "77.600")
                        .param("endLat", "12.972")
                        .param("endLng", "77.600"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SNAP_TOO_FAR"))
                .andExpect(jsonPath("$.startTooFar").value(true))
                .andExpect(jsonPath("$.endTooFar").value(false));

        verify(routeCache, never())
                .get(anyString(), anyInt(), anyInt(), anyInt());
    }
}