package com.example.comparadorhuella.lab.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.comparadorhuella.lab.dto.AugmentationDtos;
import com.example.comparadorhuella.lab.dto.ExperimentDtos;
import com.example.comparadorhuella.lab.dto.SampleDtos;
import com.example.comparadorhuella.lab.entity.DatasetEntity;
import com.example.comparadorhuella.lab.entity.ExperimentResultItemEntity;
import com.example.comparadorhuella.lab.entity.ExperimentRunEntity;
import com.example.comparadorhuella.lab.entity.FingerprintSampleEntity;
import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.AugmentationPreset;
import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.DiagnosticLayersResult;
import com.example.comparadorhuella.lab.model.MinutiaPoint;
import com.example.comparadorhuella.lab.model.TemplateInspection;
import com.example.comparadorhuella.lab.repository.DatasetRepository;
import com.example.comparadorhuella.lab.repository.ExperimentResultItemRepository;
import com.example.comparadorhuella.lab.repository.ExperimentRunRepository;
import com.example.comparadorhuella.lab.repository.FingerprintSampleRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.machinezoo.sourceafis.FingerprintMatcher;
import com.machinezoo.sourceafis.FingerprintTemplate;

@Service
public class LabExperimentService {

    private final DatasetRepository datasetRepository;
    private final FingerprintSampleRepository sampleRepository;
    private final ExperimentRunRepository experimentRunRepository;
    private final ExperimentResultItemRepository experimentItemRepository;
    private final DatasetManagementService datasetManagementService;
    private final SourceAfisEngineService engineService;
    private final FingerprintAugmentationService augmentationService;
    private final ObjectMapper objectMapper;
    private final String dbPath;
    private final double defaultThreshold;
    private final int defaultDpi;

    public LabExperimentService(
            DatasetRepository datasetRepository,
            FingerprintSampleRepository sampleRepository,
            ExperimentRunRepository experimentRunRepository,
            ExperimentResultItemRepository experimentItemRepository,
            DatasetManagementService datasetManagementService,
            SourceAfisEngineService engineService,
            FingerprintAugmentationService augmentationService,
            ObjectMapper objectMapper,
            @Value("${fingerlab.db.path:./data/fingerlab.db}") String dbPath,
            @Value("${fingerlab.default-threshold:40.0}") double defaultThreshold,
            @Value("${fingerlab.default-dpi:500}") int defaultDpi) {
        this.datasetRepository = datasetRepository;
        this.sampleRepository = sampleRepository;
        this.experimentRunRepository = experimentRunRepository;
        this.experimentItemRepository = experimentItemRepository;
        this.datasetManagementService = datasetManagementService;
        this.engineService = engineService;
        this.augmentationService = augmentationService;
        this.objectMapper = objectMapper;
        this.dbPath = dbPath;
        this.defaultThreshold = defaultThreshold;
        this.defaultDpi = defaultDpi;
    }

    @Transactional(readOnly = true)
    public SampleDtos.LabOverviewDto getOverview() {
        long dbSize = resolveDatabaseFileSize();
        return new SampleDtos.LabOverviewDto(
            "FingerLab",
            "3.18.1",
            "SQLite (Embedded)",
            dbPath,
            dbSize,
            datasetRepository.count(),
            sampleRepository.count(),
            sampleRepository.countByAugmentedFalse(),
            sampleRepository.countByAugmentedTrue(),
            experimentRunRepository.count(),
            round1(sampleRepository.findAverageMinutiaCount()),
            sampleRepository.findTotalTemplateBytes(),
            defaultThreshold,
            defaultDpi,
            datasetManagementService.listDatasets(),
            experimentRunRepository.findTop15ByOrderByCreatedAtDesc().stream()
                .map(this::toExperimentSummaryDto)
                .toList()
        );
    }

    @Transactional(readOnly = true)
    public List<SampleDtos.SampleSummaryDto> listSamples(
            Long datasetId,
            Boolean augmented,
            String subjectCode,
            String query) {
        String normalizedSubject = (subjectCode == null || subjectCode.isBlank()) ? null : subjectCode.trim();
        String normalizedQuery = (query == null || query.isBlank()) ? null : query.trim();
        return sampleRepository.findSummaries(datasetId, augmented, normalizedSubject, normalizedQuery).stream()
            .map(this::toSummaryDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<String> listSubjectCodes(Long datasetId) {
        return sampleRepository.findDistinctSubjectCodes(datasetId);
    }

    @Transactional(readOnly = true)
    public SampleDtos.SampleDetailDto getSampleDetail(Long sampleId) {
        FingerprintSampleEntity entity = getSampleOrThrow(sampleId);
        return toDetailDto(entity);
    }

    @Transactional(readOnly = true)
    public FingerprintSampleEntity getSampleBinary(Long sampleId) {
        return getSampleOrThrow(sampleId);
    }

    @Transactional(readOnly = true)
    public DiagnosticLayersResult getDiagnosticLayers(Long sampleId) {
        FingerprintSampleEntity entity = getSampleOrThrow(sampleId);
        return engineService.extractDiagnosticLayers(entity.getImageBytes(), entity.getDpi());
    }

    @Transactional
    public SampleDtos.SampleDetailDto reextractSample(Long sampleId, double dpi) {
        FingerprintSampleEntity updated = datasetManagementService.reextractTemplate(sampleId, dpi);
        return toDetailDto(updated);
    }

    @Transactional(readOnly = true)
    public AugmentationDtos.AugmentationPreviewResponse previewAugmentation(
            AugmentationDtos.AugmentationPreviewRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud de augmentación es requerida");
        }
        double threshold = effectiveThreshold(request.threshold());
        AugmentationConfig config = (request.config() == null ? AugmentationConfig.identity() : request.config()).normalized();

        byte[] sourceBytes;
        double effectiveDpi;
        Long sourceSampleId = null;
        String sourceLabel;
        byte[] originalTemplateBytes;
        AugmentationDtos.SpecimenMetrics originalMetrics;

        if (request.sampleId() != null) {
            FingerprintSampleEntity sample = getSampleOrThrow(request.sampleId());
            sourceSampleId = sample.getId();
            sourceLabel = sample.getLabel();
            sourceBytes = sample.getImageBytes();
            effectiveDpi = request.dpi() != null ? request.dpi() : sample.getDpi();
            originalTemplateBytes = sample.getTemplateBytes();
            originalMetrics = new AugmentationDtos.SpecimenMetrics(
                sample.getWidth(),
                sample.getHeight(),
                sample.getTemplateWidth(),
                sample.getTemplateHeight(),
                sample.getDpi(),
                sample.getTemplateBytes().length,
                sample.getTemplateMemoryBytes(),
                sample.getMinutiaCount(),
                sample.getEndingCount(),
                sample.getBifurcationCount(),
                sample.getExtractionTimeMs(),
                parseMinutiaeJson(sample.getMinutiaeJson())
            );
        } else if (request.imageBase64() != null && !request.imageBase64().isBlank()) {
            sourceBytes = ImageCodecUtils.decodeBase64(request.imageBase64());
            effectiveDpi = request.dpi() != null ? request.dpi() : defaultDpi;
            sourceLabel = "Imagen cargada";
            TemplateInspection orig = engineService.extract(sourceBytes, effectiveDpi);
            sourceBytes = orig.normalizedPngBytes();
            originalTemplateBytes = orig.templateBytes();
            originalMetrics = toSpecimenMetrics(orig);
        } else {
            throw new IllegalArgumentException("Debes indicar sampleId o imageBase64");
        }

        byte[] augmentedPng = augmentationService.apply(sourceBytes, config);
        TemplateInspection augInspection = engineService.extract(augmentedPng, effectiveDpi);
        DetailedMatchResult match = engineService.compareDetailed(
            originalTemplateBytes,
            augInspection.templateBytes(),
            threshold
        );

        return new AugmentationDtos.AugmentationPreviewResponse(
            sourceSampleId,
            sourceLabel,
            ImageCodecUtils.toPngDataUrl(sourceBytes),
            ImageCodecUtils.toPngDataUrl(augInspection.normalizedPngBytes()),
            config,
            config.toSummary(),
            originalMetrics,
            toSpecimenMetrics(augInspection),
            match
        );
    }

    @Transactional
    public AugmentationDtos.SaveAugmentationResponse saveAugmentedVariant(
            AugmentationDtos.SaveAugmentationRequest request) {
        if (request == null || request.sampleId() == null) {
            throw new IllegalArgumentException("sampleId es requerido para guardar la variante aumentada");
        }
        FingerprintSampleEntity parent = getSampleOrThrow(request.sampleId());
        AugmentationConfig config = (request.config() == null ? AugmentationConfig.identity() : request.config()).normalized();
        double effectiveDpi = request.dpi() != null ? request.dpi() : parent.getDpi();
        double threshold = effectiveThreshold(request.threshold());

        byte[] augmentedPng = augmentationService.apply(parent.getImageBytes(), config);
        String summary = config.toSummary();
        String label = (request.customLabel() != null && !request.customLabel().isBlank())
            ? request.customLabel().trim()
            : parent.getLabel() + " [" + summary + "]";

        long variantIdx = sampleRepository.findByParentSampleId(parent.getId()).size() + 1L;
        String fileName = stripExtension(parent.getFileName()) + "_aug" + variantIdx + ".png";

        FingerprintSampleEntity saved = datasetManagementService.saveExtractedSample(
            parent.getDataset(),
            parent.getSubjectCode(),
            parent.getImpressionCode() + "-aug" + variantIdx,
            label,
            fileName,
            "PNG",
            augmentedPng,
            effectiveDpi,
            true,
            parent.getId(),
            config
        );

        DetailedMatchResult match = engineService.compareDetailed(
            parent.getTemplateBytes(),
            saved.getTemplateBytes(),
            threshold
        );

        return new AugmentationDtos.SaveAugmentationResponse(toDetailDto(saved), match);
    }

    @Transactional
    public ExperimentDtos.CompareResponse compareOneToOne(ExperimentDtos.CompareRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud de comparación es requerida");
        }
        double threshold = effectiveThreshold(request.threshold());
        ResolvedSpecimen probe = resolveSpecimen(
            request.probeSampleId(), request.probeImageBase64(), request.probeDpi(), request.probeAugmentation(), "Sonda");
        ResolvedSpecimen candidate = resolveSpecimen(
            request.candidateSampleId(), request.candidateImageBase64(), request.candidateDpi(), null, "Candidata");

        DetailedMatchResult match = engineService.compareDetailed(
            probe.templateBytes(),
            candidate.templateBytes(),
            threshold
        );

        boolean sameSubject = probe.subjectCode() != null
            && candidate.subjectCode() != null
            && probe.subjectCode().equalsIgnoreCase(candidate.subjectCode());

        Long experimentId = null;
        if (!Boolean.FALSE.equals(request.saveExperiment())) {
            ExperimentRunEntity run = new ExperimentRunEntity();
            String expName = (request.experimentName() != null && !request.experimentName().isBlank())
                ? request.experimentName().trim()
                : "1:1 · " + probe.specimen().label() + " vs " + candidate.specimen().label();
            run.setName(truncate(expName, 180));
            run.setExperimentType(ExperimentRunEntity.ExperimentType.VERIFY_1_TO_1);
            run.setThreshold(threshold);
            run.setProbeSampleId(probe.specimen().sampleId());
            run.setCandidateSampleId(candidate.specimen().sampleId());
            run.setTotalComparisons(1);
            run.setMatchedCount(match.matched() ? 1 : 0);
            run.setBestScore(match.score());
            run.setDurationMs(match.durationMs());
            run.setConfigJson(toJson(Map.of(
                "threshold", threshold,
                "probeSampleId", String.valueOf(probe.specimen().sampleId()),
                "candidateSampleId", String.valueOf(candidate.specimen().sampleId()),
                "sameSubject", sameSubject
            )));
            run.setSummaryJson(toJson(Map.of(
                "score", match.score(),
                "matched", match.matched(),
                "matchedMinutiaeCount", match.matchedMinutiaeCount(),
                "sameSubject", sameSubject
            )));
            run = experimentRunRepository.save(run);

            ExperimentResultItemEntity item = new ExperimentResultItemEntity();
            item.setExperiment(run);
            item.setProbeSampleId(probe.specimen().sampleId());
            item.setProbeLabel(probe.specimen().label());
            item.setCandidateSampleId(candidate.specimen().sampleId());
            item.setCandidateLabel(candidate.specimen().label());
            item.setSameSubject(sameSubject);
            item.setTransformLabel(probe.specimen().augmentationSummary());
            item.setScore(match.score());
            item.setMatched(match.matched());
            item.setMatchedMinutiaeCount(match.matchedMinutiaeCount());
            item.setMinutiaCount(probe.specimen().minutiaCount());
            item.setDurationMs(match.durationMs());
            experimentItemRepository.save(item);
            experimentId = run.getId();
        }

        return new ExperimentDtos.CompareResponse(
            experimentId,
            probe.specimen(),
            candidate.specimen(),
            sameSubject,
            match
        );
    }

    @Transactional
    public ExperimentDtos.IdentifyResponse identifyOneToMany(ExperimentDtos.IdentifyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("La solicitud de búsqueda 1:N es requerida");
        }
        double threshold = effectiveThreshold(request.threshold());
        boolean includeAugmented = !Boolean.FALSE.equals(request.includeAugmented());
        boolean excludeSelf = Boolean.TRUE.equals(request.excludeSelf());
        int topK = request.topK() != null ? Math.max(1, Math.min(200, request.topK())) : 25;

        ResolvedSpecimen probe = resolveSpecimen(
            request.probeSampleId(), request.probeImageBase64(), request.probeDpi(), request.probeAugmentation(), "Sonda 1:N");

        List<FingerprintSampleRepository.SampleTemplateView> candidates =
            sampleRepository.findTemplatesForSearch(request.datasetId(), includeAugmented);

        FingerprintTemplate probeTemplate = engineService.deserializeTemplate(probe.templateBytes());
        FingerprintMatcher matcher = new FingerprintMatcher(probeTemplate);

        long startNanos = System.nanoTime();
        List<ScoredCandidate> scored = new ArrayList<>(candidates.size());
        int matchedCount = 0;

        for (FingerprintSampleRepository.SampleTemplateView c : candidates) {
            if (excludeSelf && probe.specimen().sampleId() != null && probe.specimen().sampleId().equals(c.getId())) {
                continue;
            }
            double score = round2(engineService.matchFast(matcher, engineService.deserializeTemplate(c.getTemplateBytes())));
            boolean matched = score >= threshold;
            if (matched) {
                matchedCount++;
            }
            boolean sameSubject = probe.subjectCode() != null && probe.subjectCode().equalsIgnoreCase(c.getSubjectCode());
            scored.add(new ScoredCandidate(c, score, matched, sameSubject));
        }
        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        double cps = round1((scored.size() * 1000.0) / elapsedMs);

        scored.sort(Comparator.comparingDouble(ScoredCandidate::score).reversed());
        List<ExperimentDtos.IdentifyHit> hits = new ArrayList<>();
        int rank = 1;
        for (ScoredCandidate sc : scored.stream().limit(topK).toList()) {
            FingerprintSampleRepository.SampleTemplateView c = sc.view();
            hits.add(new ExperimentDtos.IdentifyHit(
                rank++,
                c.getId(),
                c.getDatasetId(),
                c.getDatasetCode(),
                c.getSubjectCode(),
                c.getImpressionCode(),
                c.getLabel(),
                c.isAugmented(),
                c.getParentSampleId(),
                c.getAugmentationSummary(),
                c.getMinutiaCount(),
                sc.score(),
                sc.matched(),
                sc.sameSubject(),
                "/api/lab/samples/" + c.getId() + "/image"
            ));
        }

        Long experimentId = null;
        if (!Boolean.FALSE.equals(request.saveExperiment())) {
            ExperimentRunEntity run = new ExperimentRunEntity();
            String expName = (request.experimentName() != null && !request.experimentName().isBlank())
                ? request.experimentName().trim()
                : "1:N · " + probe.specimen().label() + " (" + scored.size() + " candidatas)";
            run.setName(truncate(expName, 180));
            run.setExperimentType(ExperimentRunEntity.ExperimentType.IDENTIFY_1_TO_N);
            run.setThreshold(threshold);
            run.setProbeSampleId(probe.specimen().sampleId());
            run.setDatasetId(request.datasetId());
            run.setTotalComparisons(scored.size());
            run.setMatchedCount(matchedCount);
            run.setBestScore(hits.isEmpty() ? 0.0 : hits.get(0).score());
            run.setDurationMs(elapsedMs);
            run.setConfigJson(toJson(Map.of(
                "threshold", threshold,
                "includeAugmented", includeAugmented,
                "excludeSelf", excludeSelf,
                "topK", topK
            )));
            run.setSummaryJson(toJson(Map.of(
                "evaluated", scored.size(),
                "matchedCount", matchedCount,
                "bestScore", hits.isEmpty() ? 0.0 : hits.get(0).score(),
                "comparisonsPerSecond", cps
            )));
            run = experimentRunRepository.save(run);

            for (ExperimentDtos.IdentifyHit hit : hits) {
                ExperimentResultItemEntity item = new ExperimentResultItemEntity();
                item.setExperiment(run);
                item.setProbeSampleId(probe.specimen().sampleId());
                item.setProbeLabel(probe.specimen().label());
                item.setCandidateSampleId(hit.sampleId());
                item.setCandidateLabel(hit.label());
                item.setSameSubject(hit.sameSubject());
                item.setTransformLabel(hit.augmentationSummary());
                item.setScore(hit.score());
                item.setMatched(hit.matched());
                item.setMatchedMinutiaeCount(0);
                item.setMinutiaCount(hit.minutiaCount());
                item.setDurationMs(0);
                experimentItemRepository.save(item);
            }
            experimentId = run.getId();
        }

        return new ExperimentDtos.IdentifyResponse(
            experimentId,
            probe.specimen(),
            threshold,
            scored.size(),
            matchedCount,
            elapsedMs,
            cps,
            hits
        );
    }

    @Transactional
    public ExperimentDtos.AugmentationSweepResponse runAugmentationSweep(
            ExperimentDtos.AugmentationSweepRequest request) {
        if (request == null || request.sampleId() == null) {
            throw new IllegalArgumentException("sampleId es requerido para el barrido de augmentación");
        }
        FingerprintSampleEntity source = getSampleOrThrow(request.sampleId());
        double threshold = effectiveThreshold(request.threshold());
        boolean saveVariants = Boolean.TRUE.equals(request.saveVariants());

        List<AugmentationPreset> allPresets = augmentationService.listPresets();
        List<AugmentationPreset> selected;
        if (request.presetCodes() != null && !request.presetCodes().isEmpty()) {
            Set<String> codes = request.presetCodes().stream().map(String::toLowerCase).collect(Collectors.toSet());
            selected = allPresets.stream()
                .filter(p -> codes.contains(p.code().toLowerCase()))
                .toList();
            if (selected.isEmpty()) {
                selected = allPresets;
            }
        } else {
            selected = allPresets;
        }

        long totalStart = System.nanoTime();
        FingerprintTemplate baseTemplate = engineService.deserializeTemplate(source.getTemplateBytes());

        List<ExperimentDtos.SweepItemResult> results = new ArrayList<>(selected.size());
        int passed = 0;
        double scoreSum = 0.0;
        double bestScore = 0.0;

        for (AugmentationPreset preset : selected) {
            long itemStart = System.nanoTime();
            byte[] augBytes = augmentationService.apply(source.getImageBytes(), preset.config());
            TemplateInspection augInspection = engineService.extract(augBytes, source.getDpi());
            DetailedMatchResult match = engineService.compareDetailed(
                baseTemplate,
                engineService.deserializeTemplate(augInspection.templateBytes()),
                threshold
            );
            long itemMs = Math.max(1L, (System.nanoTime() - itemStart) / 1_000_000L);

            Long savedVariantId = null;
            if (saveVariants) {
                FingerprintSampleEntity saved = datasetManagementService.saveExtractedSample(
                    source.getDataset(),
                    source.getSubjectCode(),
                    source.getImpressionCode() + "-" + preset.code(),
                    source.getLabel() + " [" + preset.name() + "]",
                    stripExtension(source.getFileName()) + "_" + preset.code() + ".png",
                    "PNG",
                    augInspection.normalizedPngBytes(),
                    source.getDpi(),
                    true,
                    source.getId(),
                    preset.config()
                );
                savedVariantId = saved.getId();
            }

            if (match.matched()) {
                passed++;
            }
            scoreSum += match.score();
            bestScore = Math.max(bestScore, match.score());
            double retentionPct = source.getMinutiaCount() > 0
                ? round1((augInspection.minutiaCount() * 100.0) / source.getMinutiaCount())
                : 0.0;

            results.add(new ExperimentDtos.SweepItemResult(
                preset.code(),
                preset.name(),
                preset.category(),
                preset.config().toSummary(),
                preset.config(),
                match.score(),
                match.matched(),
                augInspection.minutiaCount(),
                match.matchedMinutiaeCount(),
                retentionPct,
                itemMs,
                savedVariantId,
                ImageCodecUtils.toPngDataUrl(augInspection.normalizedPngBytes())
            ));
        }

        long totalDurationMs = Math.max(1L, (System.nanoTime() - totalStart) / 1_000_000L);
        double avgScore = selected.isEmpty() ? 0.0 : round2(scoreSum / selected.size());
        double passRate = selected.isEmpty() ? 0.0 : round1((passed * 100.0) / selected.size());

        ExperimentRunEntity run = new ExperimentRunEntity();
        String expName = (request.experimentName() != null && !request.experimentName().isBlank())
            ? request.experimentName().trim()
            : "Stress Sweep · " + source.getLabel() + " (" + selected.size() + " transformaciones)";
        run.setName(truncate(expName, 180));
        run.setExperimentType(ExperimentRunEntity.ExperimentType.AUGMENTATION_SWEEP);
        run.setThreshold(threshold);
        run.setProbeSampleId(source.getId());
        run.setDatasetId(source.getDataset().getId());
        run.setTotalComparisons(selected.size());
        run.setMatchedCount(passed);
        run.setBestScore(round2(bestScore));
        run.setDurationMs(totalDurationMs);
        run.setConfigJson(toJson(Map.of(
            "sampleId", source.getId(),
            "threshold", threshold,
            "saveVariants", saveVariants,
            "presetCount", selected.size()
        )));
        run.setSummaryJson(toJson(Map.of(
            "passedCount", passed,
            "totalPresets", selected.size(),
            "passRatePct", passRate,
            "averageScore", avgScore
        )));
        run = experimentRunRepository.save(run);

        for (ExperimentDtos.SweepItemResult itemResult : results) {
            ExperimentResultItemEntity item = new ExperimentResultItemEntity();
            item.setExperiment(run);
            item.setProbeSampleId(source.getId());
            item.setProbeLabel(source.getLabel());
            item.setCandidateSampleId(itemResult.savedVariantId());
            item.setCandidateLabel(itemResult.presetName());
            item.setSameSubject(true);
            item.setTransformLabel(itemResult.summary());
            item.setScore(itemResult.score());
            item.setMatched(itemResult.matched());
            item.setMatchedMinutiaeCount(itemResult.matchedMinutiaeCount());
            item.setMinutiaCount(itemResult.minutiaCount());
            item.setDurationMs(itemResult.durationMs());
            experimentItemRepository.save(item);
        }

        return new ExperimentDtos.AugmentationSweepResponse(
            run.getId(),
            source.getId(),
            source.getLabel(),
            source.getMinutiaCount(),
            threshold,
            selected.size(),
            passed,
            passRate,
            avgScore,
            totalDurationMs,
            results
        );
    }

    @Transactional
    public ExperimentDtos.DatasetBenchmarkResponse runDatasetBenchmark(
            ExperimentDtos.DatasetBenchmarkRequest request) {
        if (request == null || request.datasetId() == null) {
            throw new IllegalArgumentException("datasetId es requerido para el benchmark");
        }
        DatasetEntity dataset = datasetRepository.findById(request.datasetId())
            .orElseThrow(() -> new NoSuchElementException("Dataset no encontrado: " + request.datasetId()));
        boolean includeAugmented = Boolean.TRUE.equals(request.includeAugmented());
        double threshold = effectiveThreshold(request.threshold());
        int maxImpostorPairs = request.maxImpostorPairs() != null
            ? Math.max(20, Math.min(3000, request.maxImpostorPairs()))
            : 500;

        List<FingerprintSampleRepository.SampleTemplateView> samples =
            sampleRepository.findTemplatesForSearch(dataset.getId(), includeAugmented);
        if (samples.size() < 2) {
            throw new IllegalArgumentException("El dataset necesita al menos 2 huellas para ejecutar el benchmark");
        }

        long startNanos = System.nanoTime();
        List<FingerprintTemplate> templates = samples.stream()
            .map(s -> engineService.deserializeTemplate(s.getTemplateBytes()))
            .toList();

        List<Double> genuineScores = new ArrayList<>();
        List<Double> impostorScores = new ArrayList<>();
        List<ExperimentDtos.BenchmarkPairSample> allPairs = new ArrayList<>();

        int n = samples.size();
        int totalPossibleImpostors = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (!samples.get(i).getSubjectCode().equalsIgnoreCase(samples.get(j).getSubjectCode())) {
                    totalPossibleImpostors++;
                }
            }
        }
        int impostorStride = Math.max(1, totalPossibleImpostors / maxImpostorPairs);
        int impostorSeen = 0;

        for (int i = 0; i < n; i++) {
            FingerprintSampleRepository.SampleTemplateView probe = samples.get(i);
            FingerprintMatcher matcher = new FingerprintMatcher(templates.get(i));

            for (int j = i + 1; j < n; j++) {
                FingerprintSampleRepository.SampleTemplateView cand = samples.get(j);
                boolean sameSubject = probe.getSubjectCode().equalsIgnoreCase(cand.getSubjectCode());
                if (!sameSubject) {
                    if (impostorSeen++ % impostorStride != 0 && impostorScores.size() >= maxImpostorPairs) {
                        continue;
                    }
                    if (impostorScores.size() >= maxImpostorPairs) {
                        continue;
                    }
                }
                double score = round2(engineService.matchFast(matcher, templates.get(j)));
                boolean matched = score >= threshold;
                if (sameSubject) {
                    genuineScores.add(score);
                } else {
                    impostorScores.add(score);
                }
                allPairs.add(new ExperimentDtos.BenchmarkPairSample(
                    probe.getId(), probe.getLabel(), cand.getId(), cand.getLabel(), sameSubject, score, matched));
            }
        }

        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        int subjectCount = (int) samples.stream().map(FingerprintSampleRepository.SampleTemplateView::getSubjectCode).distinct().count();

        double genuineMean = mean(genuineScores);
        double genuineMin = genuineScores.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
        double genuineMax = genuineScores.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        double impostorMean = mean(impostorScores);
        double impostorMax = impostorScores.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);

        double farPct = computeFarPct(impostorScores, threshold);
        double frrPct = computeFrrPct(genuineScores, threshold);
        double tarPct = round2(100.0 - frrPct);
        int totalEval = genuineScores.size() + impostorScores.size();
        long correct = genuineScores.stream().filter(s -> s >= threshold).count()
            + impostorScores.stream().filter(s -> s < threshold).count();
        double accuracyPct = totalEval == 0 ? 0.0 : round2((correct * 100.0) / totalEval);

        List<ExperimentDtos.ThresholdPoint> curve = new ArrayList<>();
        double bestEerDiff = Double.MAX_VALUE;
        double eerPct = 0.0;
        double eerThreshold = threshold;
        for (double t = 0.0; t <= 100.0; t += 5.0) {
            double far = computeFarPct(impostorScores, t);
            double frr = computeFrrPct(genuineScores, t);
            double tar = round2(100.0 - frr);
            curve.add(new ExperimentDtos.ThresholdPoint(t, far, frr, tar));
            double diff = Math.abs(far - frr);
            if (!genuineScores.isEmpty() && !impostorScores.isEmpty() && diff < bestEerDiff) {
                bestEerDiff = diff;
                eerPct = round2((far + frr) / 2.0);
                eerThreshold = t;
            }
        }

        List<ExperimentDtos.HistogramBin> histogram = buildHistogram(genuineScores, impostorScores);

        // Pick notable pairs: false rejects, false accepts, hardest genuines & highest impostors
        List<ExperimentDtos.BenchmarkPairSample> notable = new ArrayList<>();
        allPairs.stream()
            .filter(p -> p.sameSubject() && !p.matched())
            .sorted(Comparator.comparingDouble(ExperimentDtos.BenchmarkPairSample::score))
            .limit(15)
            .forEach(notable::add);
        allPairs.stream()
            .filter(p -> !p.sameSubject() && p.matched())
            .sorted(Comparator.comparingDouble(ExperimentDtos.BenchmarkPairSample::score).reversed())
            .limit(15)
            .forEach(notable::add);
        allPairs.stream()
            .filter(ExperimentDtos.BenchmarkPairSample::sameSubject)
            .sorted(Comparator.comparingDouble(ExperimentDtos.BenchmarkPairSample::score).reversed())
            .limit(10)
            .forEach(p -> {
                if (!notable.contains(p)) notable.add(p);
            });
        allPairs.stream()
            .filter(p -> !p.sameSubject())
            .sorted(Comparator.comparingDouble(ExperimentDtos.BenchmarkPairSample::score).reversed())
            .limit(10)
            .forEach(p -> {
                if (!notable.contains(p)) notable.add(p);
            });

        ExperimentRunEntity run = new ExperimentRunEntity();
        String expName = (request.experimentName() != null && !request.experimentName().isBlank())
            ? request.experimentName().trim()
            : "Benchmark · " + dataset.getName() + " (" + totalEval + " pares)";
        run.setName(truncate(expName, 180));
        run.setExperimentType(ExperimentRunEntity.ExperimentType.DATASET_BENCHMARK);
        run.setThreshold(threshold);
        run.setDatasetId(dataset.getId());
        run.setTotalComparisons(totalEval);
        run.setMatchedCount((int) allPairs.stream().filter(ExperimentDtos.BenchmarkPairSample::matched).count());
        run.setBestScore(round2(Math.max(genuineMax, impostorMax)));
        run.setDurationMs(elapsedMs);
        run.setConfigJson(toJson(Map.of(
            "datasetId", dataset.getId(),
            "includeAugmented", includeAugmented,
            "threshold", threshold,
            "maxImpostorPairs", maxImpostorPairs
        )));
        Map<String, Object> summaryMap = new LinkedHashMap<>();
        summaryMap.put("genuinePairCount", genuineScores.size());
        summaryMap.put("impostorPairCount", impostorScores.size());
        summaryMap.put("genuineMean", genuineMean);
        summaryMap.put("impostorMean", impostorMean);
        summaryMap.put("farPct", farPct);
        summaryMap.put("frrPct", frrPct);
        summaryMap.put("eerPct", eerPct);
        summaryMap.put("eerThreshold", eerThreshold);
        summaryMap.put("accuracyPct", accuracyPct);
        run.setSummaryJson(toJson(summaryMap));
        run = experimentRunRepository.save(run);

        for (ExperimentDtos.BenchmarkPairSample p : notable) {
            ExperimentResultItemEntity item = new ExperimentResultItemEntity();
            item.setExperiment(run);
            item.setProbeSampleId(p.probeSampleId());
            item.setProbeLabel(p.probeLabel());
            item.setCandidateSampleId(p.candidateSampleId());
            item.setCandidateLabel(p.candidateLabel());
            item.setSameSubject(p.sameSubject());
            item.setTransformLabel(p.sameSubject() ? "GENUINE" : "IMPOSTOR");
            item.setScore(p.score());
            item.setMatched(p.matched());
            item.setMatchedMinutiaeCount(0);
            item.setMinutiaCount(0);
            item.setDurationMs(0);
            experimentItemRepository.save(item);
        }

        return new ExperimentDtos.DatasetBenchmarkResponse(
            run.getId(),
            dataset.getId(),
            dataset.getName(),
            threshold,
            samples.size(),
            subjectCount,
            genuineScores.size(),
            impostorScores.size(),
            genuineMean,
            round2(genuineMin),
            round2(genuineMax),
            impostorMean,
            round2(impostorMax),
            farPct,
            frrPct,
            tarPct,
            accuracyPct,
            eerPct,
            eerThreshold,
            elapsedMs,
            curve,
            histogram,
            notable
        );
    }

    @Transactional(readOnly = true)
    public List<ExperimentDtos.ExperimentSummaryDto> listExperiments() {
        return experimentRunRepository.findAllByOrderByCreatedAtDesc().stream()
            .map(this::toExperimentSummaryDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public ExperimentDtos.ExperimentDetailDto getExperimentDetail(Long experimentId) {
        ExperimentRunEntity run = experimentRunRepository.findById(experimentId)
            .orElseThrow(() -> new NoSuchElementException("Experimento no encontrado: " + experimentId));
        List<ExperimentDtos.ExperimentItemDto> items = experimentItemRepository
            .findByExperimentIdOrderByIdAsc(run.getId()).stream()
            .map(i -> new ExperimentDtos.ExperimentItemDto(
                i.getId(),
                i.getProbeSampleId(),
                i.getProbeLabel(),
                i.getCandidateSampleId(),
                i.getCandidateLabel(),
                i.isSameSubject(),
                i.getTransformLabel(),
                i.getScore(),
                i.isMatched(),
                i.getMatchedMinutiaeCount(),
                i.getMinutiaCount(),
                i.getDurationMs()
            ))
            .toList();
        return new ExperimentDtos.ExperimentDetailDto(toExperimentSummaryDto(run), run.getConfigJson(), items);
    }

    @Transactional
    public void deleteExperiment(Long experimentId) {
        if (!experimentRunRepository.existsById(experimentId)) {
            throw new NoSuchElementException("Experimento no encontrado: " + experimentId);
        }
        experimentItemRepository.deleteByExperimentId(experimentId);
        experimentRunRepository.deleteById(experimentId);
    }

    private ResolvedSpecimen resolveSpecimen(
            Long sampleId,
            String base64,
            Double dpi,
            AugmentationConfig augmentation,
            String fallbackLabel) {
        if (sampleId != null) {
            FingerprintSampleEntity entity = getSampleOrThrow(sampleId);
            if (augmentation != null && !"identity".equals(augmentation.normalized().toSummary())) {
                AugmentationConfig norm = augmentation.normalized();
                double effectiveDpi = dpi != null ? dpi : entity.getDpi();
                byte[] augBytes = augmentationService.apply(entity.getImageBytes(), norm);
                TemplateInspection insp = engineService.extract(augBytes, effectiveDpi);
                ExperimentDtos.CompareSpecimen spec = new ExperimentDtos.CompareSpecimen(
                    entity.getId(),
                    entity.getLabel() + " [" + norm.toSummary() + "]",
                    entity.getSubjectCode(),
                    entity.getDataset().getCode(),
                    true,
                    norm.toSummary(),
                    insp.imageWidth(),
                    insp.imageHeight(),
                    insp.templateWidth(),
                    insp.templateHeight(),
                    insp.dpi(),
                    insp.minutiaCount(),
                    insp.endingCount(),
                    insp.bifurcationCount(),
                    ImageCodecUtils.toPngDataUrl(insp.normalizedPngBytes()),
                    insp.minutiae()
                );
                return new ResolvedSpecimen(spec, insp.templateBytes(), entity.getSubjectCode());
            }
            ExperimentDtos.CompareSpecimen spec = new ExperimentDtos.CompareSpecimen(
                entity.getId(),
                entity.getLabel(),
                entity.getSubjectCode(),
                entity.getDataset().getCode(),
                entity.isAugmented(),
                entity.getAugmentationSummary(),
                entity.getWidth(),
                entity.getHeight(),
                entity.getTemplateWidth(),
                entity.getTemplateHeight(),
                entity.getDpi(),
                entity.getMinutiaCount(),
                entity.getEndingCount(),
                entity.getBifurcationCount(),
                "/api/lab/samples/" + entity.getId() + "/image",
                parseMinutiaeJson(entity.getMinutiaeJson())
            );
            return new ResolvedSpecimen(spec, entity.getTemplateBytes(), entity.getSubjectCode());
        }

        if (base64 != null && !base64.isBlank()) {
            byte[] raw = ImageCodecUtils.decodeBase64(base64);
            double effectiveDpi = dpi != null ? dpi : defaultDpi;
            String augSummary = null;
            boolean isAug = false;
            if (augmentation != null && !"identity".equals(augmentation.normalized().toSummary())) {
                raw = augmentationService.apply(raw, augmentation);
                augSummary = augmentation.normalized().toSummary();
                isAug = true;
            }
            TemplateInspection insp = engineService.extract(raw, effectiveDpi);
            ExperimentDtos.CompareSpecimen spec = new ExperimentDtos.CompareSpecimen(
                null,
                fallbackLabel + (augSummary != null ? " [" + augSummary + "]" : ""),
                null,
                "ad-hoc",
                isAug,
                augSummary,
                insp.imageWidth(),
                insp.imageHeight(),
                insp.templateWidth(),
                insp.templateHeight(),
                insp.dpi(),
                insp.minutiaCount(),
                insp.endingCount(),
                insp.bifurcationCount(),
                ImageCodecUtils.toPngDataUrl(insp.normalizedPngBytes()),
                insp.minutiae()
            );
            return new ResolvedSpecimen(spec, insp.templateBytes(), null);
        }

        throw new IllegalArgumentException("Debes especificar sampleId o imagen en Base64 para " + fallbackLabel);
    }

    private FingerprintSampleEntity getSampleOrThrow(Long sampleId) {
        return sampleRepository.findById(sampleId)
            .orElseThrow(() -> new NoSuchElementException("Muestra no encontrada: " + sampleId));
    }

    private SampleDtos.SampleSummaryDto toSummaryDto(FingerprintSampleRepository.SampleSummaryView v) {
        return new SampleDtos.SampleSummaryDto(
            v.getId(),
            v.getDatasetId(),
            v.getDatasetCode(),
            v.getDatasetName(),
            v.getSubjectCode(),
            v.getImpressionCode(),
            v.getLabel(),
            v.getFileName(),
            v.getOriginalFormat(),
            v.getWidth(),
            v.getHeight(),
            v.getTemplateWidth(),
            v.getTemplateHeight(),
            v.getDpi(),
            v.getTemplateVersion(),
            v.getTemplateMemoryBytes(),
            v.getMinutiaCount(),
            v.getEndingCount(),
            v.getBifurcationCount(),
            v.getExtractionTimeMs(),
            v.isAugmented(),
            v.getParentSampleId(),
            v.getAugmentationSummary(),
            v.getSha256(),
            "/api/lab/samples/" + v.getId() + "/image",
            v.getCreatedAt()
        );
    }

    private SampleDtos.SampleSummaryDto toSummaryDto(FingerprintSampleEntity s) {
        return new SampleDtos.SampleSummaryDto(
            s.getId(),
            s.getDataset().getId(),
            s.getDataset().getCode(),
            s.getDataset().getName(),
            s.getSubjectCode(),
            s.getImpressionCode(),
            s.getLabel(),
            s.getFileName(),
            s.getOriginalFormat(),
            s.getWidth(),
            s.getHeight(),
            s.getTemplateWidth(),
            s.getTemplateHeight(),
            s.getDpi(),
            s.getTemplateVersion(),
            s.getTemplateMemoryBytes(),
            s.getMinutiaCount(),
            s.getEndingCount(),
            s.getBifurcationCount(),
            s.getExtractionTimeMs(),
            s.isAugmented(),
            s.getParentSampleId(),
            s.getAugmentationSummary(),
            s.getSha256(),
            "/api/lab/samples/" + s.getId() + "/image",
            s.getCreatedAt()
        );
    }

    private SampleDtos.SampleDetailDto toDetailDto(FingerprintSampleEntity entity) {
        byte[] tpl = entity.getTemplateBytes();
        int previewLen = Math.min(tpl.length, 48);
        String hex = HexFormat.ofDelimiter(" ").formatHex(tpl, 0, previewLen);
        if (tpl.length > previewLen) {
            hex = hex + " ...";
        }
        AugmentationConfig augCfg = null;
        if (entity.getAugmentationConfigJson() != null && !entity.getAugmentationConfigJson().isBlank()) {
            try {
                augCfg = objectMapper.readValue(entity.getAugmentationConfigJson(), AugmentationConfig.class);
            } catch (JsonProcessingException ignored) {
                augCfg = null;
            }
        }
        List<SampleDtos.SampleSummaryDto> children = sampleRepository.findByParentSampleId(entity.getId()).stream()
            .map(this::toSummaryDto)
            .toList();

        return new SampleDtos.SampleDetailDto(
            toSummaryDto(entity),
            tpl.length,
            hex,
            parseMinutiaeJson(entity.getMinutiaeJson()),
            augCfg,
            children
        );
    }

    private ExperimentDtos.ExperimentSummaryDto toExperimentSummaryDto(ExperimentRunEntity e) {
        return new ExperimentDtos.ExperimentSummaryDto(
            e.getId(),
            e.getName(),
            e.getExperimentType(),
            e.getThreshold(),
            e.getProbeSampleId(),
            e.getCandidateSampleId(),
            e.getDatasetId(),
            e.getTotalComparisons(),
            e.getMatchedCount(),
            e.getBestScore(),
            e.getDurationMs(),
            e.getSummaryJson(),
            e.getCreatedAt()
        );
    }

    private AugmentationDtos.SpecimenMetrics toSpecimenMetrics(TemplateInspection insp) {
        return new AugmentationDtos.SpecimenMetrics(
            insp.imageWidth(),
            insp.imageHeight(),
            insp.templateWidth(),
            insp.templateHeight(),
            insp.dpi(),
            insp.templateByteSize(),
            insp.templateMemoryBytes(),
            insp.minutiaCount(),
            insp.endingCount(),
            insp.bifurcationCount(),
            insp.extractionTimeMs(),
            insp.minutiae()
        );
    }

    private List<MinutiaPoint> parseMinutiaeJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<MinutiaPoint>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private List<ExperimentDtos.HistogramBin> buildHistogram(List<Double> genuine, List<Double> impostor) {
        double[] bounds = {0, 10, 20, 30, 40, 50, 60, 80, 100, 150, 10000};
        String[] labels = {"0-10", "10-20", "20-30", "30-40", "40-50", "50-60", "60-80", "80-100", "100-150", "150+"};
        List<ExperimentDtos.HistogramBin> bins = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            double lo = bounds[i];
            double hi = bounds[i + 1];
            int gCount = (int) genuine.stream().filter(v -> v >= lo && v < hi).count();
            int iCount = (int) impostor.stream().filter(v -> v >= lo && v < hi).count();
            bins.add(new ExperimentDtos.HistogramBin(labels[i], lo, hi, gCount, iCount));
        }
        return bins;
    }

    private double computeFarPct(List<Double> impostorScores, double threshold) {
        if (impostorScores.isEmpty()) return 0.0;
        long falseAccepts = impostorScores.stream().filter(s -> s >= threshold).count();
        return round2((falseAccepts * 100.0) / impostorScores.size());
    }

    private double computeFrrPct(List<Double> genuineScores, double threshold) {
        if (genuineScores.isEmpty()) return 0.0;
        long falseRejects = genuineScores.stream().filter(s -> s < threshold).count();
        return round2((falseRejects * 100.0) / genuineScores.size());
    }

    private double mean(List<Double> values) {
        if (values.isEmpty()) return 0.0;
        return round2(values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));
    }

    private double effectiveThreshold(Double provided) {
        if (provided == null || !Double.isFinite(provided) || provided < 0) {
            return defaultThreshold;
        }
        return provided;
    }

    private long resolveDatabaseFileSize() {
        try {
            Path base = Path.of(dbPath).toAbsolutePath().normalize();
            long total = Files.exists(base) ? Files.size(base) : 0L;
            Path wal = Path.of(base + "-wal");
            Path shm = Path.of(base + "-shm");
            if (Files.exists(wal)) {
                total += Files.size(wal);
            }
            if (Files.exists(shm)) {
                total += Files.size(shm);
            }
            return total;
        } catch (Exception e) {
            return 0L;
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private static String stripExtension(String name) {
        if (name == null) return "sample";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) return s;
        return s.substring(0, max - 3) + "...";
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private record ResolvedSpecimen(
        ExperimentDtos.CompareSpecimen specimen,
        byte[] templateBytes,
        String subjectCode
    ) {}

    private record ScoredCandidate(
        FingerprintSampleRepository.SampleTemplateView view,
        double score,
        boolean matched,
        boolean sameSubject
    ) {}
}
