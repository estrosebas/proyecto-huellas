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

import com.example.comparadorhuella.lab.dto.CicdDtos;
import com.example.comparadorhuella.lab.service.MockCicdService;

@RestController
@RequestMapping("/api/lab/cicd")
public class LabCicdController {

    private final MockCicdService cicdService;

    public LabCicdController(MockCicdService cicdService) {
        this.cicdService = cicdService;
    }

    @GetMapping("/metadata")
    public CicdDtos.CicdMetadataDto metadata() {
        return cicdService.getMetadata();
    }

    @GetMapping("/runs")
    public List<CicdDtos.CicdRunDto> listRuns() {
        return cicdService.listRuns();
    }

    @GetMapping("/runs/{id}")
    public CicdDtos.CicdRunDto getRun(@PathVariable Long id) {
        return cicdService.getRun(id);
    }

    @PostMapping("/trigger")
    public CicdDtos.CicdRunDto triggerRun(@RequestBody(required = false) CicdDtos.TriggerCicdRequest request) {
        return cicdService.triggerRun(request);
    }

    @DeleteMapping("/runs/{id}")
    public ResponseEntity<Void> deleteRun(@PathVariable Long id) {
        cicdService.deleteRun(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/runs")
    public ResponseEntity<Void> clearRuns() {
        cicdService.clearAllRuns();
        return ResponseEntity.noContent().build();
    }
}
