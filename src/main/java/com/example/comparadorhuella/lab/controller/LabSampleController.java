package com.example.comparadorhuella.lab.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.lab.dto.SampleDtos;
import com.example.comparadorhuella.lab.entity.FingerprintSampleEntity;
import com.example.comparadorhuella.lab.model.DiagnosticLayersResult;
import com.example.comparadorhuella.lab.service.DatasetManagementService;
import com.example.comparadorhuella.lab.service.LabExperimentService;

@RestController
@RequestMapping("/api/lab/samples")
public class LabSampleController {

    private final LabExperimentService experimentService;
    private final DatasetManagementService datasetService;

    public LabSampleController(
            LabExperimentService experimentService,
            DatasetManagementService datasetService) {
        this.experimentService = experimentService;
        this.datasetService = datasetService;
    }

    @GetMapping
    public List<SampleDtos.SampleSummaryDto> listSamples(
            @RequestParam(required = false) Long datasetId,
            @RequestParam(required = false) Boolean augmented,
            @RequestParam(required = false) String subjectCode,
            @RequestParam(required = false) String query) {
        return experimentService.listSamples(datasetId, augmented, subjectCode, query);
    }

    @GetMapping("/subjects")
    public List<String> listSubjects(@RequestParam(required = false) Long datasetId) {
        return experimentService.listSubjectCodes(datasetId);
    }

    @GetMapping("/{id}")
    public SampleDtos.SampleDetailDto getSample(@PathVariable Long id) {
        return experimentService.getSampleDetail(id);
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> getSampleImage(@PathVariable Long id) {
        FingerprintSampleEntity sample = experimentService.getSampleBinary(id);
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .cacheControl(CacheControl.maxAge(Duration.ofHours(12)).cachePublic())
            .eTag("\"" + sample.getSha256() + "\"")
            .body(sample.getImageBytes());
    }

    @GetMapping("/{id}/layers")
    public DiagnosticLayersResult getDiagnosticLayers(@PathVariable Long id) {
        return experimentService.getDiagnosticLayers(id);
    }

    @PostMapping("/{id}/reextract")
    public SampleDtos.SampleDetailDto reextractSample(
            @PathVariable Long id,
            @RequestBody SampleDtos.ReextractRequest request) {
        double dpi = request != null ? request.dpi() : 500.0;
        return experimentService.reextractSample(id, dpi);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSample(@PathVariable Long id) {
        datasetService.deleteSample(id);
        return ResponseEntity.noContent().build();
    }
}
