package com.example.comparadorhuella.lab.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.comparadorhuella.lab.entity.ExperimentRunEntity;
import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.MinutiaPoint;

public final class ExperimentDtos {

    private ExperimentDtos() {}

    public record CompareRequest(
        Long probeSampleId,
        String probeImageBase64,
        Double probeDpi,
        AugmentationConfig probeAugmentation,
        Long candidateSampleId,
        String candidateImageBase64,
        Double candidateDpi,
        Double threshold,
        Boolean saveExperiment,
        String experimentName
    ) {}

    public record CompareSpecimen(
        Long sampleId,
        String label,
        String subjectCode,
        String datasetCode,
        boolean augmented,
        String augmentationSummary,
        int imageWidth,
        int imageHeight,
        int templateWidth,
        int templateHeight,
        double dpi,
        int minutiaCount,
        int endingCount,
        int bifurcationCount,
        String imageUrlOrDataUrl,
        List<MinutiaPoint> minutiae
    ) {}

    public record CompareResponse(
        Long experimentId,
        CompareSpecimen probe,
        CompareSpecimen candidate,
        boolean sameSubject,
        DetailedMatchResult match
    ) {}

    public record IdentifyRequest(
        Long probeSampleId,
        String probeImageBase64,
        Double probeDpi,
        AugmentationConfig probeAugmentation,
        Long datasetId,
        Boolean includeAugmented,
        Boolean excludeSelf,
        Double threshold,
        Integer topK,
        Boolean saveExperiment,
        String experimentName
    ) {}

    public record IdentifyHit(
        int rank,
        Long sampleId,
        Long datasetId,
        String datasetCode,
        String subjectCode,
        String impressionCode,
        String label,
        boolean augmented,
        Long parentSampleId,
        String augmentationSummary,
        int minutiaCount,
        double score,
        boolean matched,
        boolean sameSubject,
        String imageUrl
    ) {}

    public record IdentifyResponse(
        Long experimentId,
        CompareSpecimen probe,
        double threshold,
        int totalCandidatesEvaluated,
        int matchedCount,
        long durationMs,
        double comparisonsPerSecond,
        List<IdentifyHit> hits
    ) {}

    public record AugmentationSweepRequest(
        Long sampleId,
        List<String> presetCodes,
        Double threshold,
        Boolean saveVariants,
        String experimentName
    ) {}

    public record SweepItemResult(
        String presetCode,
        String presetName,
        String category,
        String summary,
        AugmentationConfig config,
        double score,
        boolean matched,
        int minutiaCount,
        int matchedMinutiaeCount,
        double minutiaeRetentionPct,
        long durationMs,
        Long savedVariantId,
        String thumbnailDataUrl
    ) {}

    public record AugmentationSweepResponse(
        Long experimentId,
        Long sourceSampleId,
        String sourceLabel,
        int sourceMinutiaCount,
        double threshold,
        int totalPresets,
        int passedCount,
        double passRatePct,
        double averageScore,
        long totalDurationMs,
        List<SweepItemResult> items
    ) {}

    public record DatasetBenchmarkRequest(
        Long datasetId,
        Boolean includeAugmented,
        Double threshold,
        Integer maxImpostorPairs,
        String experimentName
    ) {}

    public record ThresholdPoint(
        double threshold,
        double farPct,
        double frrPct,
        double tarPct
    ) {}

    public record HistogramBin(
        String rangeLabel,
        double minScore,
        double maxScore,
        int genuineCount,
        int impostorCount
    ) {}

    public record BenchmarkPairSample(
        Long probeSampleId,
        String probeLabel,
        Long candidateSampleId,
        String candidateLabel,
        boolean sameSubject,
        double score,
        boolean matched
    ) {}

    public record DatasetBenchmarkResponse(
        Long experimentId,
        Long datasetId,
        String datasetName,
        double threshold,
        int sampleCount,
        int subjectCount,
        int genuinePairCount,
        int impostorPairCount,
        double genuineMean,
        double genuineMin,
        double genuineMax,
        double impostorMean,
        double impostorMax,
        double farPct,
        double frrPct,
        double tarPct,
        double accuracyPct,
        double eerPct,
        double eerThreshold,
        long durationMs,
        List<ThresholdPoint> thresholdCurve,
        List<HistogramBin> histogram,
        List<BenchmarkPairSample> notablePairs
    ) {}

    public record ExperimentSummaryDto(
        Long id,
        String name,
        ExperimentRunEntity.ExperimentType experimentType,
        double threshold,
        Long probeSampleId,
        Long candidateSampleId,
        Long datasetId,
        int totalComparisons,
        int matchedCount,
        double bestScore,
        long durationMs,
        String summaryJson,
        LocalDateTime createdAt
    ) {}

    public record ExperimentItemDto(
        Long id,
        Long probeSampleId,
        String probeLabel,
        Long candidateSampleId,
        String candidateLabel,
        boolean sameSubject,
        String transformLabel,
        double score,
        boolean matched,
        int matchedMinutiaeCount,
        int minutiaCount,
        long durationMs
    ) {}

    public record ExperimentDetailDto(
        ExperimentSummaryDto summary,
        String configJson,
        List<ExperimentItemDto> items
    ) {}
}
