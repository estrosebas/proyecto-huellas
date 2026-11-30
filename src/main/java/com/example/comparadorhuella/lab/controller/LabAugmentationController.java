package com.example.comparadorhuella.lab.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.comparadorhuella.lab.dto.AugmentationDtos;
import com.example.comparadorhuella.lab.model.AugmentationPreset;
import com.example.comparadorhuella.lab.service.FingerprintAugmentationService;
import com.example.comparadorhuella.lab.service.LabExperimentService;

@RestController
@RequestMapping("/api/lab/augment")
public class LabAugmentationController {

    private final FingerprintAugmentationService augmentationService;
    private final LabExperimentService experimentService;

    public LabAugmentationController(
            FingerprintAugmentationService augmentationService,
            LabExperimentService experimentService) {
        this.augmentationService = augmentationService;
        this.experimentService = experimentService;
    }

    @GetMapping("/presets")
    public List<AugmentationPreset> listPresets() {
        return augmentationService.listPresets();
    }

    @PostMapping("/preview")
    public AugmentationDtos.AugmentationPreviewResponse preview(
            @RequestBody AugmentationDtos.AugmentationPreviewRequest request) {
        return experimentService.previewAugmentation(request);
    }

    @PostMapping("/save")
    public AugmentationDtos.SaveAugmentationResponse saveVariant(
            @RequestBody AugmentationDtos.SaveAugmentationRequest request) {
        return experimentService.saveAugmentedVariant(request);
    }
}
