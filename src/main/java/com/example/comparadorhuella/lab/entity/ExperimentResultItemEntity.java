package com.example.comparadorhuella.lab.entity;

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
    name = "lab_experiment_items",
    indexes = {
        @Index(name = "idx_lab_exp_items_run", columnList = "experiment_id")
    }
)
public class ExperimentResultItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experiment_id", nullable = false)
    private ExperimentRunEntity experiment;

    @Column(name = "probe_sample_id")
    private Long probeSampleId;

    @Column(name = "probe_label", length = 180)
    private String probeLabel;

    @Column(name = "candidate_sample_id")
    private Long candidateSampleId;

    @Column(name = "candidate_label", length = 180)
    private String candidateLabel;

    @Column(name = "same_subject", nullable = false)
    private boolean sameSubject;

    @Column(name = "transform_label", length = 160)
    private String transformLabel;

    @Column(name = "score", nullable = false)
    private double score;

    @Column(name = "matched", nullable = false)
    private boolean matched;

    @Column(name = "matched_minutiae_count", nullable = false)
    private int matchedMinutiaeCount;

    @Column(name = "minutia_count", nullable = false)
    private int minutiaCount;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    public ExperimentResultItemEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ExperimentRunEntity getExperiment() { return experiment; }
    public void setExperiment(ExperimentRunEntity experiment) { this.experiment = experiment; }

    public Long getProbeSampleId() { return probeSampleId; }
    public void setProbeSampleId(Long probeSampleId) { this.probeSampleId = probeSampleId; }

    public String getProbeLabel() { return probeLabel; }
    public void setProbeLabel(String probeLabel) { this.probeLabel = probeLabel; }

    public Long getCandidateSampleId() { return candidateSampleId; }
    public void setCandidateSampleId(Long candidateSampleId) { this.candidateSampleId = candidateSampleId; }

    public String getCandidateLabel() { return candidateLabel; }
    public void setCandidateLabel(String candidateLabel) { this.candidateLabel = candidateLabel; }

    public boolean isSameSubject() { return sameSubject; }
    public void setSameSubject(boolean sameSubject) { this.sameSubject = sameSubject; }

    public String getTransformLabel() { return transformLabel; }
    public void setTransformLabel(String transformLabel) { this.transformLabel = transformLabel; }

    public double getScore() { return score; }
    public void setScore(double score) { this.score = score; }

    public boolean isMatched() { return matched; }
    public void setMatched(boolean matched) { this.matched = matched; }

    public int getMatchedMinutiaeCount() { return matchedMinutiaeCount; }
    public void setMatchedMinutiaeCount(int matchedMinutiaeCount) { this.matchedMinutiaeCount = matchedMinutiaeCount; }

    public int getMinutiaCount() { return minutiaCount; }
    public void setMinutiaCount(int minutiaCount) { this.minutiaCount = minutiaCount; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
}
