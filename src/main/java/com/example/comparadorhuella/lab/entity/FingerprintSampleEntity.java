package com.example.comparadorhuella.lab.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(
    name = "lab_samples",
    indexes = {
        @Index(name = "idx_lab_samples_dataset", columnList = "dataset_id"),
        @Index(name = "idx_lab_samples_subject", columnList = "subject_code"),
        @Index(name = "idx_lab_samples_parent", columnList = "parent_sample_id"),
        @Index(name = "idx_lab_samples_augmented", columnList = "is_augmented")
    }
)
public class FingerprintSampleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dataset_id", nullable = false)
    private DatasetEntity dataset;

    @Column(name = "subject_code", nullable = false, length = 64)
    private String subjectCode;

    @Column(name = "impression_code", nullable = false, length = 64)
    private String impressionCode;

    @Column(name = "label", nullable = false, length = 180)
    private String label;

    @Column(name = "file_name", nullable = false, length = 200)
    private String fileName;

    @Column(name = "original_format", nullable = false, length = 16)
    private String originalFormat;

    @Column(name = "mime_type", nullable = false, length = 64)
    private String mimeType = "image/png";

    @Column(name = "width", nullable = false)
    private int width;

    @Column(name = "height", nullable = false)
    private int height;

    @Column(name = "template_width", nullable = false)
    private int templateWidth;

    @Column(name = "template_height", nullable = false)
    private int templateHeight;

    @Column(name = "dpi", nullable = false)
    private double dpi = 500.0;

    @Column(name = "image_bytes", nullable = false, columnDefinition = "BLOB")
    private byte[] imageBytes;

    @Column(name = "template_bytes", nullable = false, columnDefinition = "BLOB")
    private byte[] templateBytes;

    @Column(name = "template_version", length = 32)
    private String templateVersion;

    @Column(name = "template_memory_bytes", nullable = false)
    private int templateMemoryBytes;

    @Column(name = "minutia_count", nullable = false)
    private int minutiaCount;

    @Column(name = "ending_count", nullable = false)
    private int endingCount;

    @Column(name = "bifurcation_count", nullable = false)
    private int bifurcationCount;

    @Column(name = "minutiae_json", nullable = false, columnDefinition = "TEXT")
    private String minutiaeJson;

    @Column(name = "extraction_time_ms", nullable = false)
    private long extractionTimeMs;

    @Column(name = "is_augmented", nullable = false)
    private boolean augmented;

    @Column(name = "parent_sample_id")
    private Long parentSampleId;

    @Column(name = "augmentation_summary", length = 255)
    private String augmentationSummary;

    @Column(name = "augmentation_config_json", columnDefinition = "TEXT")
    private String augmentationConfigJson;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public FingerprintSampleEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public DatasetEntity getDataset() { return dataset; }
    public void setDataset(DatasetEntity dataset) { this.dataset = dataset; }

    public String getSubjectCode() { return subjectCode; }
    public void setSubjectCode(String subjectCode) { this.subjectCode = subjectCode; }

    public String getImpressionCode() { return impressionCode; }
    public void setImpressionCode(String impressionCode) { this.impressionCode = impressionCode; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getOriginalFormat() { return originalFormat; }
    public void setOriginalFormat(String originalFormat) { this.originalFormat = originalFormat; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }

    public int getTemplateWidth() { return templateWidth; }
    public void setTemplateWidth(int templateWidth) { this.templateWidth = templateWidth; }

    public int getTemplateHeight() { return templateHeight; }
    public void setTemplateHeight(int templateHeight) { this.templateHeight = templateHeight; }

    public double getDpi() { return dpi; }
    public void setDpi(double dpi) { this.dpi = dpi; }

    public byte[] getImageBytes() { return imageBytes; }
    public void setImageBytes(byte[] imageBytes) { this.imageBytes = imageBytes; }

    public byte[] getTemplateBytes() { return templateBytes; }
    public void setTemplateBytes(byte[] templateBytes) { this.templateBytes = templateBytes; }

    public String getTemplateVersion() { return templateVersion; }
    public void setTemplateVersion(String templateVersion) { this.templateVersion = templateVersion; }

    public int getTemplateMemoryBytes() { return templateMemoryBytes; }
    public void setTemplateMemoryBytes(int templateMemoryBytes) { this.templateMemoryBytes = templateMemoryBytes; }

    public int getMinutiaCount() { return minutiaCount; }
    public void setMinutiaCount(int minutiaCount) { this.minutiaCount = minutiaCount; }

    public int getEndingCount() { return endingCount; }
    public void setEndingCount(int endingCount) { this.endingCount = endingCount; }

    public int getBifurcationCount() { return bifurcationCount; }
    public void setBifurcationCount(int bifurcationCount) { this.bifurcationCount = bifurcationCount; }

    public String getMinutiaeJson() { return minutiaeJson; }
    public void setMinutiaeJson(String minutiaeJson) { this.minutiaeJson = minutiaeJson; }

    public long getExtractionTimeMs() { return extractionTimeMs; }
    public void setExtractionTimeMs(long extractionTimeMs) { this.extractionTimeMs = extractionTimeMs; }

    public boolean isAugmented() { return augmented; }
    public void setAugmented(boolean augmented) { this.augmented = augmented; }

    public Long getParentSampleId() { return parentSampleId; }
    public void setParentSampleId(Long parentSampleId) { this.parentSampleId = parentSampleId; }

    public String getAugmentationSummary() { return augmentationSummary; }
    public void setAugmentationSummary(String augmentationSummary) { this.augmentationSummary = augmentationSummary; }

    public String getAugmentationConfigJson() { return augmentationConfigJson; }
    public void setAugmentationConfigJson(String augmentationConfigJson) { this.augmentationConfigJson = augmentationConfigJson; }

    public String getSha256() { return sha256; }
    public void setSha256(String sha256) { this.sha256 = sha256; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
