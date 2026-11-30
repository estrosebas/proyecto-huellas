package com.example.comparadorhuella.lab.model;

public record AugmentationPreset(
    String code,
    String name,
    String category,
    String description,
    AugmentationConfig config
) {}
