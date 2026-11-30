package com.example.comparadorhuella.lab.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.comparadorhuella.lab.entity.DatasetEntity;
import com.example.comparadorhuella.lab.entity.FingerprintSampleEntity;
import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.CatalogDatasetItem;
import com.example.comparadorhuella.lab.model.DatasetDto;
import com.example.comparadorhuella.lab.model.DatasetImportResult;
import com.example.comparadorhuella.lab.model.TemplateInspection;
import com.example.comparadorhuella.lab.repository.DatasetRepository;
import com.example.comparadorhuella.lab.repository.FingerprintSampleRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class DatasetManagementService {

    private static final Logger log = LoggerFactory.getLogger(DatasetManagementService.class);
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "bmp", "tif", "tiff");
    private static final Pattern FVC_NAME_PATTERN = Pattern.compile("^([A-Za-z0-9-]+)_([A-Za-z0-9-]+)$");
    private static final List<String> STARTER_FILES = List.of("101_1.png", "101_2.png", "102_1.png", "103_1.png");

    private final DatasetRepository datasetRepository;
    private final FingerprintSampleRepository sampleRepository;
    private final DatasetCatalogService catalogService;
    private final SourceAfisEngineService engineService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public DatasetManagementService(
            DatasetRepository datasetRepository,
            FingerprintSampleRepository sampleRepository,
            DatasetCatalogService catalogService,
            SourceAfisEngineService engineService,
            ObjectMapper objectMapper) {
        this.datasetRepository = datasetRepository;
        this.sampleRepository = sampleRepository;
        this.catalogService = catalogService;
        this.engineService = engineService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    }

    @Transactional(readOnly = true)
    public List<DatasetDto> listDatasets() {
        return datasetRepository.findAllByOrderByCreatedAtDesc().stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogDatasetItem> listCatalogWithStatus() {
        Map<String, DatasetEntity> installedByCode = datasetRepository.findAll().stream()
            .collect(java.util.stream.Collectors.toMap(DatasetEntity::getCode, d -> d, (a, b) -> a));

        return catalogService.getCatalog().stream()
            .map(def -> {
                DatasetEntity existing = installedByCode.get(def.code());
                long total = existing != null ? sampleRepository.countByDatasetId(existing.getId()) : 0L;
                long augmented = existing != null ? sampleRepository.countByDatasetIdAndAugmentedTrue(existing.getId()) : 0L;
                return new CatalogDatasetItem(
                    def.code(),
                    def.name(),
                    def.description(),
                    def.sourceType(),
                    def.downloadUrl(),
                    def.sensorType(),
                    def.resolutionHint(),
                    def.defaultDpi(),
                    def.expectedSamples(),
                    def.licenseInfo(),
                    existing != null,
                    existing != null ? existing.getId() : null,
                    total,
                    augmented
                );
            })
            .toList();
    }

    @Transactional
    public DatasetImportResult importCatalogDataset(String catalogCode, Integer maxSamples) {
        DatasetCatalogService.CatalogDefinition def = catalogService.findByCode(catalogCode)
            .orElseThrow(() -> new IllegalArgumentException("Dataset del catálogo no encontrado: " + catalogCode));

        long startNanos = System.nanoTime();
        DatasetEntity dataset = datasetRepository.findByCode(def.code())
            .orElseGet(() -> datasetRepository.save(new DatasetEntity(
                def.code(),
                def.name(),
                def.description(),
                def.sourceType(),
                def.downloadUrl(),
                def.sensorType(),
                def.licenseInfo(),
                def.defaultDpi()
            )));

        int limit = (maxSamples != null && maxSamples > 0) ? maxSamples : Integer.MAX_VALUE;
        List<RawImportFile> files;
        if (def.sourceType() == DatasetEntity.SourceType.BUNDLED) {
            files = loadBundledStarterFiles();
        } else {
            files = downloadZipEntries(def.downloadUrl(), limit);
        }

        return ingestFilesIntoDataset(dataset, files, def.defaultDpi(), limit, startNanos);
    }

    @Transactional
    public DatasetImportResult importUploadedFiles(
            String datasetName,
            String datasetCode,
            double dpi,
            List<MultipartFile> uploadedFiles) {
        if (uploadedFiles == null || uploadedFiles.isEmpty()) {
            throw new IllegalArgumentException("Debes enviar al menos una imagen o archivo ZIP");
        }
        long startNanos = System.nanoTime();
        String safeName = (datasetName == null || datasetName.isBlank()) ? "Dataset personalizado" : datasetName.trim();
        String safeCode = sanitizeSlug(datasetCode != null && !datasetCode.isBlank() ? datasetCode : safeName);
        double effectiveDpi = (dpi >= 100 && dpi <= 2000) ? dpi : 500.0;

        DatasetEntity dataset = datasetRepository.findByCode(safeCode)
            .orElseGet(() -> datasetRepository.save(new DatasetEntity(
                safeCode,
                safeName,
                "Dataset cargado manualmente en FingerLab",
                DatasetEntity.SourceType.UPLOADED,
                null,
                "Manual Upload",
                "User Supplied",
                (int) Math.round(effectiveDpi)
            )));

        List<RawImportFile> rawFiles = new ArrayList<>();
        for (MultipartFile file : uploadedFiles) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            String name = file.getOriginalFilename() != null ? file.getOriginalFilename() : "sample.png";
            try {
                byte[] bytes = file.getBytes();
                if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                    rawFiles.addAll(extractZipBytes(bytes, 500));
                } else if (isSupportedImageName(name)) {
                    rawFiles.add(new RawImportFile(name, bytes));
                }
            } catch (IOException e) {
                throw new IllegalArgumentException("No se pudo leer el archivo subido: " + name, e);
            }
        }

        if (rawFiles.isEmpty()) {
            throw new IllegalArgumentException("No se encontraron imágenes válidas (PNG, JPG, BMP, TIF) en los archivos subidos");
        }

        return ingestFilesIntoDataset(dataset, rawFiles, effectiveDpi, Integer.MAX_VALUE, startNanos);
    }

    @Transactional
    public FingerprintSampleEntity saveExtractedSample(
            DatasetEntity dataset,
            String subjectCode,
            String impressionCode,
            String label,
            String fileName,
            String originalFormat,
            byte[] rawImageBytes,
            double dpi,
            boolean augmented,
            Long parentSampleId,
            AugmentationConfig augmentationConfig) {
        TemplateInspection inspection = engineService.extract(rawImageBytes, dpi);
        FingerprintSampleEntity entity = new FingerprintSampleEntity();
        entity.setDataset(dataset);
        entity.setSubjectCode(subjectCode);
        entity.setImpressionCode(impressionCode);
        entity.setLabel(label);
        entity.setFileName(fileName);
        entity.setOriginalFormat(originalFormat);
        entity.setMimeType("image/png");
        entity.setWidth(inspection.imageWidth());
        entity.setHeight(inspection.imageHeight());
        entity.setTemplateWidth(inspection.templateWidth());
        entity.setTemplateHeight(inspection.templateHeight());
        entity.setDpi(inspection.dpi());
        entity.setImageBytes(inspection.normalizedPngBytes());
        entity.setTemplateBytes(inspection.templateBytes());
        entity.setTemplateVersion(inspection.version());
        entity.setTemplateMemoryBytes(inspection.templateMemoryBytes());
        entity.setMinutiaCount(inspection.minutiaCount());
        entity.setEndingCount(inspection.endingCount());
        entity.setBifurcationCount(inspection.bifurcationCount());
        entity.setMinutiaeJson(serializeJson(inspection.minutiae()));
        entity.setExtractionTimeMs(inspection.extractionTimeMs());
        entity.setAugmented(augmented);
        entity.setParentSampleId(parentSampleId);
        if (augmentationConfig != null) {
            AugmentationConfig norm = augmentationConfig.normalized();
            entity.setAugmentationSummary(norm.toSummary());
            entity.setAugmentationConfigJson(serializeJson(norm));
        }
        entity.setSha256(inspection.sha256());
        return sampleRepository.save(entity);
    }

    @Transactional
    public FingerprintSampleEntity reextractTemplate(Long sampleId, double newDpi) {
        FingerprintSampleEntity sample = sampleRepository.findById(sampleId)
            .orElseThrow(() -> new IllegalArgumentException("Muestra no encontrada: " + sampleId));
        TemplateInspection inspection = engineService.extract(sample.getImageBytes(), newDpi);
        sample.setDpi(inspection.dpi());
        sample.setTemplateWidth(inspection.templateWidth());
        sample.setTemplateHeight(inspection.templateHeight());
        sample.setTemplateBytes(inspection.templateBytes());
        sample.setTemplateVersion(inspection.version());
        sample.setTemplateMemoryBytes(inspection.templateMemoryBytes());
        sample.setMinutiaCount(inspection.minutiaCount());
        sample.setEndingCount(inspection.endingCount());
        sample.setBifurcationCount(inspection.bifurcationCount());
        sample.setMinutiaeJson(serializeJson(inspection.minutiae()));
        sample.setExtractionTimeMs(inspection.extractionTimeMs());
        return sampleRepository.save(sample);
    }

    @Transactional
    public void deleteDataset(Long datasetId) {
        DatasetEntity dataset = datasetRepository.findById(datasetId)
            .orElseThrow(() -> new IllegalArgumentException("Dataset no encontrado: " + datasetId));
        sampleRepository.deleteByDatasetId(dataset.getId());
        datasetRepository.delete(dataset);
    }

    @Transactional
    public void deleteSample(Long sampleId) {
        if (!sampleRepository.existsById(sampleId)) {
            throw new IllegalArgumentException("Muestra no encontrada: " + sampleId);
        }
        sampleRepository.deleteById(sampleId);
    }

    public DatasetDto toDto(DatasetEntity d) {
        long originals = sampleRepository.countByDatasetIdAndAugmentedFalse(d.getId());
        long augmented = sampleRepository.countByDatasetIdAndAugmentedTrue(d.getId());
        return new DatasetDto(
            d.getId(),
            d.getCode(),
            d.getName(),
            d.getDescription(),
            d.getSourceType(),
            d.getSourceUrl(),
            d.getSensorType(),
            d.getLicenseInfo(),
            d.getDefaultDpi(),
            originals,
            augmented,
            originals + augmented,
            d.getCreatedAt()
        );
    }

    private DatasetImportResult ingestFilesIntoDataset(
            DatasetEntity dataset,
            List<RawImportFile> rawFiles,
            double dpi,
            int limit,
            long startNanos) {
        List<RawImportFile> sorted = rawFiles.stream()
            .sorted(Comparator.comparing(RawImportFile::fileName, String.CASE_INSENSITIVE_ORDER))
            .limit(limit)
            .toList();

        int imported = 0;
        int skipped = 0;
        int failed = 0;
        List<String> warnings = new ArrayList<>();

        for (RawImportFile raw : sorted) {
            try {
                ImageCodecUtils.NormalizedImage normalized = ImageCodecUtils.normalizeToPng(raw.bytes());
                if (sampleRepository.existsByDatasetIdAndSha256(dataset.getId(), normalized.sha256())) {
                    skipped++;
                    continue;
                }
                ParsedFileName parsed = parseSampleFileName(raw.fileName());
                saveExtractedSample(
                    dataset,
                    parsed.subjectCode(),
                    parsed.impressionCode(),
                    parsed.label(),
                    raw.fileName(),
                    ImageCodecUtils.detectFormat(raw.fileName()),
                    normalized.pngBytes(),
                    dpi,
                    false,
                    null,
                    null
                );
                imported++;
            } catch (Exception e) {
                failed++;
                if (warnings.size() < 10) {
                    warnings.add(raw.fileName() + ": " + e.getMessage());
                }
                log.warn("Failed to import sample {}: {}", raw.fileName(), e.getMessage());
            }
        }

        long durationMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        return new DatasetImportResult(toDto(dataset), imported, skipped, failed, durationMs, warnings);
    }

    private List<RawImportFile> loadBundledStarterFiles() {
        List<RawImportFile> list = new ArrayList<>();
        for (String name : STARTER_FILES) {
            ClassPathResource resource = new ClassPathResource("datasets/starter/" + name);
            try (InputStream is = resource.getInputStream()) {
                list.add(new RawImportFile(name, is.readAllBytes()));
            } catch (IOException e) {
                throw new IllegalStateException("No se pudo cargar la huella starter: " + name, e);
            }
        }
        return list;
    }

    private List<RawImportFile> downloadZipEntries(String url, int maxFiles) {
        log.info("Downloading remote fingerprint dataset from {}", url);
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(60))
            .header("User-Agent", "FingerLab/0.1 (Biometric Research Workbench)")
            .GET()
            .build();
        try {
            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("El servidor remoto respondió HTTP " + response.statusCode() + " al descargar " + url);
            }
            return extractZipBytes(response.body(), maxFiles);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Descarga interrumpida: " + url, e);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo descargar el dataset remoto (" + url + "): " + e.getMessage(), e);
        }
    }

    private List<RawImportFile> extractZipBytes(byte[] zipBytes, int maxFiles) throws IOException {
        List<RawImportFile> files = new ArrayList<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null && files.size() < maxFiles) {
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = entry.getName();
                if (entryName.contains("__MACOSX") || entryName.startsWith(".")) {
                    continue;
                }
                String baseName = entryName.contains("/")
                    ? entryName.substring(entryName.lastIndexOf('/') + 1)
                    : entryName;
                if (baseName.startsWith(".") || !isSupportedImageName(baseName)) {
                    continue;
                }
                byte[] content = zis.readAllBytes();
                if (content.length > 0) {
                    files.add(new RawImportFile(baseName, content));
                }
            }
        }
        return files;
    }

    private boolean isSupportedImageName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return false;
        }
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return IMAGE_EXTENSIONS.contains(ext);
    }

    public static ParsedFileName parseSampleFileName(String fileName) {
        String base = fileName;
        int slash = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        int dot = base.lastIndexOf('.');
        String stem = dot > 0 ? base.substring(0, dot) : base;

        Matcher matcher = FVC_NAME_PATTERN.matcher(stem);
        if (matcher.matches()) {
            String subject = matcher.group(1);
            String impression = matcher.group(2);
            return new ParsedFileName(subject, impression, "Sujeto " + subject + " · Imp #" + impression);
        }
        String cleaned = stem.replaceAll("[^A-Za-z0-9_-]", "_");
        if (cleaned.isBlank()) {
            cleaned = "sample";
        }
        return new ParsedFileName(cleaned, "1", stem);
    }

    private String sanitizeSlug(String raw) {
        String slug = raw.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        return slug.isBlank() ? "custom-" + System.currentTimeMillis() : slug;
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Error serializando metadatos JSON", e);
        }
    }

    public record RawImportFile(String fileName, byte[] bytes) {}

    public record ParsedFileName(String subjectCode, String impressionCode, String label) {}
}
