package com.example.comparadorhuella.lab.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.lab.dto.ExperimentDtos;
import com.example.comparadorhuella.lab.service.LabExperimentService;

@RestController
@RequestMapping("/api/lab")
public class LabExperimentController {

    private final LabExperimentService experimentService;

    public LabExperimentController(LabExperimentService experimentService) {
        this.experimentService = experimentService;
    }

    @PostMapping("/compare")
    public ExperimentDtos.CompareResponse compare(@RequestBody ExperimentDtos.CompareRequest request) {
        return experimentService.compareOneToOne(request);
    }

    @PostMapping("/identify")
    public ExperimentDtos.IdentifyResponse identify(@RequestBody ExperimentDtos.IdentifyRequest request) {
        return experimentService.identifyOneToMany(request);
    }

    @PostMapping("/experiments/augmentation-sweep")
    public ExperimentDtos.AugmentationSweepResponse runAugmentationSweep(
            @RequestBody ExperimentDtos.AugmentationSweepRequest request) {
        return experimentService.runAugmentationSweep(request);
    }

    @PostMapping("/experiments/benchmark")
    public ExperimentDtos.DatasetBenchmarkResponse runBenchmark(
            @RequestBody ExperimentDtos.DatasetBenchmarkRequest request) {
        return experimentService.runDatasetBenchmark(request);
    }

    @GetMapping("/experiments")
    public List<ExperimentDtos.ExperimentSummaryDto> listExperiments() {
        return experimentService.listExperiments();
    }

    @GetMapping("/experiments/{id}")
    public ExperimentDtos.ExperimentDetailDto getExperiment(@PathVariable Long id) {
        return experimentService.getExperimentDetail(id);
    }

    @DeleteMapping("/experiments/{id}")
    public ResponseEntity<Void> deleteExperiment(@PathVariable Long id) {
        experimentService.deleteExperiment(id);
        return ResponseEntity.noContent().build();
    }
}
