package com.example.comparadorhuella.lab.model;

import java.util.List;

public record DatasetImportResult(
    DatasetDto dataset,
    int importedCount,
    int skippedDuplicates,
    int failedCount,
    long durationMs,
    List<String> warnings
) {}
