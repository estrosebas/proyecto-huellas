package com.example.comparadorhuella.lab.model;

import com.example.comparadorhuella.lab.entity.DatasetEntity;

public record CatalogDatasetItem(
    String code,
    String name,
    String description,
    DatasetEntity.SourceType sourceType,
    String downloadUrl,
    String sensorType,
    String resolutionHint,
    int defaultDpi,
    int expectedSamples,
    String licenseInfo,
    boolean installed,
    Long installedDatasetId,
    long installedSampleCount,
    long installedAugmentedCount
) {}
