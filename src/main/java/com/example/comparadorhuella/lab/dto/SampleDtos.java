package com.example.comparadorhuella.lab.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.DatasetDto;
import com.example.comparadorhuella.lab.model.MinutiaPoint;

public final class SampleDtos {

    private SampleDtos() {}

    public record SampleSummaryDto(
        Long id,
        Long datasetId,
        String datasetCode,
        String datasetName,
        String subjectCode,
        String impressionCode,
        String label,
        String fileName,
        String originalFormat,
        int width,
        int height,
        int templateWidth,
        int templateHeight,
        double dpi,
        String templateVersion,
        int templateMemoryBytes,
        int minutiaCount,
        int endingCount,
        int bifurcationCount,
        long extractionTimeMs,
        boolean augmented,
        Long parentSampleId,
        String augmentationSummary,
        String sha256,
        String imageUrl,
        LocalDateTime createdAt
    ) {}

    public record SampleDetailDto(
        SampleSummaryDto summary,
        int templateByteSize,
        String templateHexPreview,
        List<MinutiaPoint> minutiae,
        AugmentationConfig augmentationConfig,
        List<SampleSummaryDto> augmentedVariants
    ) {}

    public record ReextractRequest(double dpi) {}

    public record LabOverviewDto(
        String appName,
        String sourceAfisVersion,
        String databaseEngine,
        String databasePath,
        long databaseSizeBytes,
        long totalDatasets,
        long totalSamples,
        long originalSamples,
        long augmentedSamples,
        long totalExperiments,
        double averageMinutiaCount,
        long totalTemplateMemoryBytes,
        double defaultThreshold,
        int defaultDpi,
        List<DatasetDto> datasets,
        List<ExperimentDtos.ExperimentSummaryDto> recentExperiments
    ) {}
}
