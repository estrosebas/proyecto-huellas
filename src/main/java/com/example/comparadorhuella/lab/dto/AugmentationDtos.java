package com.example.comparadorhuella.lab.dto;

import java.util.List;

import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.MinutiaPoint;

public final class AugmentationDtos {

    private AugmentationDtos() {}

    public record AugmentationPreviewRequest(
        Long sampleId,
        String imageBase64,
        Double dpi,
        Double threshold,
        AugmentationConfig config
    ) {}

    public record SpecimenMetrics(
        int imageWidth,
        int imageHeight,
        int templateWidth,
        int templateHeight,
        double dpi,
        int templateByteSize,
        int templateMemoryBytes,
        int minutiaCount,
        int endingCount,
        int bifurcationCount,
        long extractionTimeMs,
        List<MinutiaPoint> minutiae
    ) {}

    public record AugmentationPreviewResponse(
        Long sourceSampleId,
        String sourceLabel,
        String originalImageDataUrl,
        String augmentedImageDataUrl,
        AugmentationConfig appliedConfig,
        String summary,
        SpecimenMetrics originalMetrics,
        SpecimenMetrics augmentedMetrics,
        DetailedMatchResult matchAgainstOriginal
    ) {}

    public record SaveAugmentationRequest(
        Long sampleId,
        String customLabel,
        Double dpi,
        Double threshold,
        AugmentationConfig config
    ) {}

    public record SaveAugmentationResponse(
        SampleDtos.SampleDetailDto savedSample,
        DetailedMatchResult matchAgainstOriginal
    ) {}
}
