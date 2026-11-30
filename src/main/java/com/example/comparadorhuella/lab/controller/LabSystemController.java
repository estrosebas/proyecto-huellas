package com.example.comparadorhuella.lab.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.lab.dto.SampleDtos;
import com.example.comparadorhuella.lab.service.LabExperimentService;

@RestController
@RequestMapping("/api/lab")
public class LabSystemController {

    private final LabExperimentService experimentService;

    public LabSystemController(LabExperimentService experimentService) {
        this.experimentService = experimentService;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
            "status", "UP",
            "app", "FingerLab",
            "engine", "SourceAFIS 3.18.1",
            "database", "SQLite Embedded",
            "timestamp", Instant.now().toString()
        );
    }

    @GetMapping("/overview")
    public SampleDtos.LabOverviewDto overview() {
        return experimentService.getOverview();
    }
}
