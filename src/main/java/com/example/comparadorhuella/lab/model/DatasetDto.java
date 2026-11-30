package com.example.comparadorhuella.lab.model;

import java.time.LocalDateTime;

import com.example.comparadorhuella.lab.entity.DatasetEntity;

public record DatasetDto(
    Long id,
    String code,
    String name,
    String description,
    DatasetEntity.SourceType sourceType,
    String sourceUrl,
    String sensorType,
    String licenseInfo,
    int defaultDpi,
    long originalCount,
    long augmentedCount,
    long totalCount,
    LocalDateTime createdAt
) {}
