package com.example.comparadorhuella.lab.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class CicdDtos {

    private CicdDtos() {}

    public record TriggerCicdRequest(
        String pipelineType,
        String triggerEvent,
        String branchOrTag,
        String commitMessage,
        String scenario,
        String triggeredBy
    ) {}

    public record CicdStageDto(
        int order,
        String key,
        String name,
        String job,
        String status,
        long durationMs,
        String summary,
        List<String> logs
    ) {}

    public record CicdRunDto(
        Long id,
        int runNumber,
        String pipelineType,
        String triggerEvent,
        String branchOrTag,
        String commitSha,
        String commitMessage,
        String scenario,
        String status,
        long durationMs,
        String artifactName,
        String artifactSha256,
        String triggeredBy,
        boolean mockMode,
        List<CicdStageDto> stages,
        LocalDateTime createdAt
    ) {}

    public record WorkflowDefinitionDto(
        String fileName,
        String title,
        String triggerSummary,
        String yamlContent
    ) {}

    public record CicdScenarioDto(
        String code,
        String name,
        String description,
        String expectedOutcome
    ) {}

    public record CicdMetadataDto(
        boolean mockMode,
        String disclaimer,
        List<CicdScenarioDto> scenarios,
        List<WorkflowDefinitionDto> workflows
    ) {}
}
