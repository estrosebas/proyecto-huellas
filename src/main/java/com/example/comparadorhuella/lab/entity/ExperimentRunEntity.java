package com.example.comparadorhuella.lab.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "lab_experiments")
public class ExperimentRunEntity {

    public enum ExperimentType {
        VERIFY_1_TO_1,
        IDENTIFY_1_TO_N,
        AUGMENTATION_SWEEP,
        DATASET_BENCHMARK
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "experiment_type", nullable = false, length = 32)
    private ExperimentType experimentType;

    @Column(name = "threshold", nullable = false)
    private double threshold;

    @Column(name = "probe_sample_id")
    private Long probeSampleId;

    @Column(name = "candidate_sample_id")
    private Long candidateSampleId;

    @Column(name = "dataset_id")
    private Long datasetId;

    @Column(name = "total_comparisons", nullable = false)
    private int totalComparisons;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "best_score", nullable = false)
    private double bestScore;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "config_json", columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "summary_json", columnDefinition = "TEXT")
    private String summaryJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ExperimentRunEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public ExperimentType getExperimentType() { return experimentType; }
    public void setExperimentType(ExperimentType experimentType) { this.experimentType = experimentType; }

    public double getThreshold() { return threshold; }
    public void setThreshold(double threshold) { this.threshold = threshold; }

    public Long getProbeSampleId() { return probeSampleId; }
    public void setProbeSampleId(Long probeSampleId) { this.probeSampleId = probeSampleId; }

    public Long getCandidateSampleId() { return candidateSampleId; }
    public void setCandidateSampleId(Long candidateSampleId) { this.candidateSampleId = candidateSampleId; }

    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }

    public int getTotalComparisons() { return totalComparisons; }
    public void setTotalComparisons(int totalComparisons) { this.totalComparisons = totalComparisons; }

    public int getMatchedCount() { return matchedCount; }
    public void setMatchedCount(int matchedCount) { this.matchedCount = matchedCount; }

    public double getBestScore() { return bestScore; }
    public void setBestScore(double bestScore) { this.bestScore = bestScore; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }

    public String getConfigJson() { return configJson; }
    public void setConfigJson(String configJson) { this.configJson = configJson; }

    public String getSummaryJson() { return summaryJson; }
    public void setSummaryJson(String summaryJson) { this.summaryJson = summaryJson; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
