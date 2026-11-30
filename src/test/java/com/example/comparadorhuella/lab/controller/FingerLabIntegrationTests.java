package com.example.comparadorhuella.lab.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.comparadorhuella.lab.dto.AugmentationDtos;
import com.example.comparadorhuella.lab.dto.ExperimentDtos;
import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.repository.DatasetRepository;
import com.example.comparadorhuella.lab.repository.ExperimentResultItemRepository;
import com.example.comparadorhuella.lab.repository.ExperimentRunRepository;
import com.example.comparadorhuella.lab.repository.FingerprintSampleRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FingerLabIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ExperimentResultItemRepository itemRepository;

    @Autowired
    private ExperimentRunRepository runRepository;

    @Autowired
    private FingerprintSampleRepository sampleRepository;

    @Autowired
    private DatasetRepository datasetRepository;

    @BeforeEach
    void cleanDatabase() {
        itemRepository.deleteAll();
        runRepository.deleteAll();
        sampleRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void endToEndLabWorkflowImportAugmentCompareIdentifySweepAndBenchmark() throws Exception {
        // 1. Health check
        mockMvc.perform(get("/api/lab/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.app").value("FingerLab"));

        // 2. Import bundled starter dataset
        MvcResult importRes = mockMvc.perform(post("/api/lab/catalog/starter-sourceafis/import"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importedCount").value(4))
            .andExpect(jsonPath("$.skippedDuplicates").value(0))
            .andReturn();
        Long datasetId = objectMapper.readTree(importRes.getResponse().getContentAsString())
            .path("dataset").path("id").asLong();

        // Re-importing same starter dataset deduplicates cleanly
        mockMvc.perform(post("/api/lab/catalog/starter-sourceafis/import"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importedCount").value(0))
            .andExpect(jsonPath("$.skippedDuplicates").value(4));

        // 3. List samples and find 101_1, 101_2, 102_1
        MvcResult listRes = mockMvc.perform(get("/api/lab/samples").param("datasetId", datasetId.toString()))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode samples = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(samples).hasSize(4);

        Long id101_1 = findSampleId(samples, "101", "1");
        Long id101_2 = findSampleId(samples, "101", "2");
        Long id102_1 = findSampleId(samples, "102", "1");
        assertThat(id101_1).isNotNull();
        assertThat(id101_2).isNotNull();
        assertThat(id102_1).isNotNull();

        // 4. Inspect sample detail, binary PNG image, and SourceAFIS diagnostic layers
        mockMvc.perform(get("/api/lab/samples/{id}", id101_1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.minutiae.length()").isNumber())
            .andExpect(jsonPath("$.templateByteSize").isNumber());

        mockMvc.perform(get("/api/lab/samples/{id}/image", id101_1))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/api/lab/samples/{id}/layers", id101_1))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.layers['binarized-image']").isString());

        // 5. Preview and save rotated augmented variant to SQLite
        AugmentationConfig rot30 = new AugmentationConfig(
            30, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);

        mockMvc.perform(post("/api/lab/augment/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new AugmentationDtos.AugmentationPreviewRequest(id101_1, null, 500.0, 40.0, rot30))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.matchAgainstOriginal.matched").value(true))
            .andExpect(jsonPath("$.summary").value("rot +30°"));

        MvcResult saveAugRes = mockMvc.perform(post("/api/lab/augment/save")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(
                    new AugmentationDtos.SaveAugmentationRequest(id101_1, "Prueba Rotada 30", 500.0, 40.0, rot30))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.savedSample.summary.augmented").value(true))
            .andExpect(jsonPath("$.savedSample.summary.parentSampleId").value(id101_1))
            .andReturn();
        Long augVariantId = objectMapper.readTree(saveAugRes.getResponse().getContentAsString())
            .path("savedSample").path("summary").path("id").asLong();

        // 6. 1:1 Comparison with pairing transparency
        mockMvc.perform(post("/api/lab/compare")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExperimentDtos.CompareRequest(
                    augVariantId, null, null, null, id101_2, null, null, 40.0, true, "Rot30 vs 101_2"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sameSubject").value(true))
            .andExpect(jsonPath("$.match.matched").value(true))
            .andExpect(jsonPath("$.match.pairs.length()").isNumber());

        // 7. 1:N Identification using augmented variant as probe
        mockMvc.perform(post("/api/lab/identify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExperimentDtos.IdentifyRequest(
                    augVariantId, null, null, null, datasetId, false, true, 40.0, 5, true, "Search Rot30"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCandidatesEvaluated").value(4))
            .andExpect(jsonPath("$.hits[0].subjectCode").value("101"))
            .andExpect(jsonPath("$.hits[0].matched").value(true));

        // 8. Augmentation stress sweep
        MvcResult sweepRes = mockMvc.perform(post("/api/lab/experiments/augmentation-sweep")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExperimentDtos.AugmentationSweepRequest(
                    id101_1, List.of("rot-15", "rot-90", "flip-h", "invert-tone"), 40.0, false, "Mini Sweep"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalPresets").value(4))
            .andExpect(jsonPath("$.items.length()").value(4))
            .andReturn();
        Long sweepExpId = objectMapper.readTree(sweepRes.getResponse().getContentAsString())
            .path("experimentId").asLong();

        // 9. Dataset biometric benchmark
        mockMvc.perform(post("/api/lab/experiments/benchmark")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new ExperimentDtos.DatasetBenchmarkRequest(
                    datasetId, false, 40.0, 100, "Starter Benchmark"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.genuinePairCount").value(1))
            .andExpect(jsonPath("$.impostorPairCount").value(5))
            .andExpect(jsonPath("$.thresholdCurve.length()").value(21))
            .andExpect(jsonPath("$.histogram.length()").value(10));

        // 10. Verify experiment retrieval and deletion
        mockMvc.perform(get("/api/lab/experiments/{id}", sweepExpId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(4));

        mockMvc.perform(delete("/api/lab/experiments/{id}", sweepExpId))
            .andExpect(status().isNoContent());

        // 11. Upload ZIP dataset via multipart
        byte[] samplePng = new ClassPathResource("datasets/starter/102_1.png").getContentAsByteArray();
        ByteArrayOutputStream zipOut = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(zipOut)) {
            zos.putNextEntry(new ZipEntry("201_1.png"));
            zos.write(samplePng);
            zos.closeEntry();
        }
        MockMultipartFile zipFile = new MockMultipartFile(
            "files", "custom_set.zip", "application/zip", zipOut.toByteArray());

        mockMvc.perform(multipart("/api/lab/datasets/upload")
                .file(zipFile)
                .param("datasetName", "Custom ZIP Set")
                .param("dpi", "500"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.importedCount").value(1))
            .andExpect(jsonPath("$.dataset.code").value("custom-zip-set"));

        // 12. Overview telemetry reflects persisted state
        mockMvc.perform(get("/api/lab/overview"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalDatasets").value(2))
            .andExpect(jsonPath("$.totalSamples").value(6))
            .andExpect(jsonPath("$.augmentedSamples").value(1));
    }

    private Long findSampleId(JsonNode array, String subject, String impression) {
        for (JsonNode n : array) {
            if (subject.equals(n.path("subjectCode").asText()) && impression.equals(n.path("impressionCode").asText())) {
                return n.path("id").asLong();
            }
        }
        return null;
    }
}
