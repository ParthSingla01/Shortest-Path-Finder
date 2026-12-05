package com.parth.routing.graph;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "routing.public-limits.enabled=true")
@AutoConfigureMockMvc
class PublicApiGuardIntegrationTest {
    @Autowired private MockMvc mockMvc;

    @Test void rejectsOversizedAssistantBodyBeforeController() throws Exception {
        mockMvc.perform(post("/api/assistant/interpret").content(new byte[4097]))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test void rejectsOtherMethodsBeforeController() throws Exception {
        mockMvc.perform(put("/api/assistant/interpret"))

                .andExpect(status().isMethodNotAllowed());
    }
}
