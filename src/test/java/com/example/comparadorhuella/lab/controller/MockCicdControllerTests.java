package com.example.comparadorhuella.lab.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.comparadorhuella.lab.dto.CicdDtos;
import com.example.comparadorhuella.lab.repository.MockCicdRunRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MockCicdControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockCicdRunRepository cicdRunRepository;

    @BeforeEach
    void clearRuns() {
        cicdRunRepository.deleteAll();
    }

    @Test
    void exposesMetadataAndSimulatesGreenAndFailedQualityGatePipelines() throws Exception {
        mockMvc.perform(get("/api/lab/cicd/metadata"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.mockMode").value(true))
            .andExpect(jsonPath("$.scenarios.length()").value(4))
            .andExpect(jsonPath("$.workflows.length()").value(2));

        // Trigger Green CI Build
        MvcResult greenRes = mockMvc.perform(post("/api/lab/cicd/trigger")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CicdDtos.TriggerCicdRequest(
                    "CI", "push", "main", "test: green pipeline", "GREEN_PASS", "profesor"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.runNumber").value(1))
            .andExpect(jsonPath("$.status").value("PASSED"))
            .andExpect(jsonPath("$.artifactName").value("fingerlab-0.1.0.jar"))
            .andExpect(jsonPath("$.stages.length()").value(6))
            .andReturn();
        Long greenId = objectMapper.readTree(greenRes.getResponse().getContentAsString()).path("id").asLong();

        // Trigger Biometric Regression Failure (Quality Gate)
        mockMvc.perform(post("/api/lab/cicd/trigger")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CicdDtos.TriggerCicdRequest(
                    "CI", "pull_request", "feat/broken", "test: red gate", "FAIL_BIOMETRIC_TEST", "profesor"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.runNumber").value(2))
            .andExpect(jsonPath("$.status").value("FAILED"))
            .andExpect(jsonPath("$.stages[2].status").value("FAILED"))
            .andExpect(jsonPath("$.stages[3].status").value("SKIPPED"))
            .andExpect(jsonPath("$.artifactName").doesNotExist());

        // Verify persisted run list and deletion
        mockMvc.perform(get("/api/lab/cicd/runs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(delete("/api/lab/cicd/runs/{id}", greenId))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/lab/cicd/runs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }
}
