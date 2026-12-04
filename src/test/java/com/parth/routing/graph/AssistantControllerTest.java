package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AssistantController.class)
class AssistantControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeminiRouteClient gemini;

    @MockitoBean
    private GeoapifyGeocoder geocoder;

    @Test
    void returnsIntentAndPlaceCandidates() throws Exception {
        RouteIntent intent = new RouteIntent(
                "Indiranagar", "Whitefield", "distance", true);

        when(gemini.interpret(anyString())).thenReturn(
                new GeminiRouteResponseParser.ParsedResponse(
                        Optional.of(intent), Optional.empty()));

        when(geocoder.search("Indiranagar")).thenReturn(List.of(
                new GeoapifyGeocoder.PlaceCandidate(
                        "Indiranagar, Bengaluru", 12.97, 77.64)));

        when(geocoder.search("Whitefield")).thenReturn(List.of(
                new GeoapifyGeocoder.PlaceCandidate(
                        "Whitefield, Bengaluru", 12.98, 77.74)));

        mockMvc.perform(post("/api/assistant/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Indiranagar to Whitefield"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intent.origin").value("Indiranagar"))
                .andExpect(jsonPath("$.intent.destination").value("Whitefield"))
                .andExpect(jsonPath("$.intent.avoidHighways").value(true))
                .andExpect(jsonPath("$.originCandidates[0].label")
                        .value("Indiranagar, Bengaluru"))
                .andExpect(jsonPath("$.destinationCandidates[0].label")
                        .value("Whitefield, Bengaluru"));
    }

    @Test
    void returnsClarificationWithoutGeocoding() throws Exception {
        when(gemini.interpret(anyString())).thenReturn(
                new GeminiRouteResponseParser.ParsedResponse(
                        Optional.empty(),
                        Optional.of("Where are you starting from?")));

        mockMvc.perform(post("/api/assistant/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Take me to Whitefield"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clarification")
                        .value("Where are you starting from?"))
                .andExpect(jsonPath("$.originCandidates.length()").value(0));

        verifyNoInteractions(geocoder);
    }

    @Test
    void returnsEmptyCandidateListForUnknownPlace() throws Exception {
        RouteIntent intent = new RouteIntent("Unknown", "Whitefield",
                "distance", false);

        when(gemini.interpret(anyString())).thenReturn(
                new GeminiRouteResponseParser.ParsedResponse(
                        Optional.of(intent), Optional.empty()));

        when(geocoder.search("Unknown")).thenReturn(List.of());
        when(geocoder.search("Whitefield")).thenReturn(List.of(
                new GeoapifyGeocoder.PlaceCandidate(
                        "Whitefield, Bengaluru", 12.98, 77.74)));

        mockMvc.perform(post("/api/assistant/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"Unknown to Whitefield"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originCandidates.length()").value(0));
    }

    @Test
    void rejectsEmptyMessage() throws Exception {
        mockMvc.perform(post("/api/assistant/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":" "}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(gemini, geocoder);
    }

    @Test
    void reportsProviderFailureWithoutExposingDetails() throws Exception {
        when(gemini.interpret(anyString()))
                .thenThrow(new IllegalStateException("provider failure"));

        mockMvc.perform(post("/api/assistant/interpret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message":"A to B"}
                                """))
                .andExpect(status().isServiceUnavailable());

        verifyNoInteractions(geocoder);
    }
}