package com.example.comparadorhuella.lab.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "lab_cicd_runs")
public class MockCicdRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_number", nullable = false)
    private int runNumber;

    @Column(name = "pipeline_type", nullable = false, length = 32)
    private String pipelineType;

    @Column(name = "trigger_event", nullable = false, length = 40)
    private String triggerEvent;

    @Column(name = "branch_or_tag", nullable = false, length = 80)
    private String branchOrTag;

    @Column(name = "commit_sha", nullable = false, length = 16)
    private String commitSha;

    @Column(name = "commit_message", nullable = false, length = 220)
    private String commitMessage;

    @Column(name = "scenario", nullable = false, length = 48)
    private String scenario;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "artifact_name", length = 120)
    private String artifactName;

    @Column(name = "artifact_sha256", length = 64)
    private String artifactSha256;

    @Column(name = "triggered_by", nullable = false, length = 80)
    private String triggeredBy;

    @Column(name = "stages_json", nullable = false, columnDefinition = "TEXT")
    private String stagesJson;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public MockCicdRunEntity() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getRunNumber() { return runNumber; }
    public void setRunNumber(int runNumber) { this.runNumber = runNumber; }

    public String getPipelineType() { return pipelineType; }
    public void setPipelineType(String pipelineType) { this.pipelineType = pipelineType; }

    public String getTriggerEvent() { return triggerEvent; }
    public void setTriggerEvent(String triggerEvent) { this.triggerEvent = triggerEvent; }

    public String getBranchOrTag() { return branchOrTag; }
    public void setBranchOrTag(String branchOrTag) { this.branchOrTag = branchOrTag; }

    public String getCommitSha() { return commitSha; }
    public void setCommitSha(String commitSha) { this.commitSha = commitSha; }

    public String getCommitMessage() { return commitMessage; }
    public void setCommitMessage(String commitMessage) { this.commitMessage = commitMessage; }

    public String getScenario() { return scenario; }
    public void setScenario(String scenario) { this.scenario = scenario; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }

    public String getArtifactName() { return artifactName; }
    public void setArtifactName(String artifactName) { this.artifactName = artifactName; }

    public String getArtifactSha256() { return artifactSha256; }
    public void setArtifactSha256(String artifactSha256) { this.artifactSha256 = artifactSha256; }

    public String getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(String triggeredBy) { this.triggeredBy = triggeredBy; }

    public String getStagesJson() { return stagesJson; }
    public void setStagesJson(String stagesJson) { this.stagesJson = stagesJson; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
