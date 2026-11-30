package com.example.comparadorhuella.lab.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.comparadorhuella.lab.dto.CicdDtos;
import com.example.comparadorhuella.lab.entity.MockCicdRunEntity;
import com.example.comparadorhuella.lab.repository.DatasetRepository;
import com.example.comparadorhuella.lab.repository.FingerprintSampleRepository;
import com.example.comparadorhuella.lab.repository.MockCicdRunRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class MockCicdService {

    private final MockCicdRunRepository runRepository;
    private final DatasetRepository datasetRepository;
    private final FingerprintSampleRepository sampleRepository;
    private final SourceAfisEngineService engineService;
    private final ObjectMapper objectMapper;

    public MockCicdService(
            MockCicdRunRepository runRepository,
            DatasetRepository datasetRepository,
            FingerprintSampleRepository sampleRepository,
            SourceAfisEngineService engineService,
            ObjectMapper objectMapper) {
        this.runRepository = runRepository;
        this.datasetRepository = datasetRepository;
        this.sampleRepository = sampleRepository;
        this.engineService = engineService;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public CicdDtos.CicdMetadataDto getMetadata() {
        List<CicdDtos.CicdScenarioDto> scenarios = List.of(
            new CicdDtos.CicdScenarioDto(
                "GREEN_PASS",
                "Pipeline exitoso (Green Build + Release)",
                "Simula compilación Vue/PrimeVue, verificación biométrica SourceAFIS en vivo, empaquetado Fat JAR, smoke test y publicación de artefacto.",
                "PASSED"
            ),
            new CicdDtos.CicdScenarioDto(
                "FAIL_BIOMETRIC_TEST",
                "Fallo en test biométrico (Quality Gate)",
                "Simula una regresión en SourceAFIS donde una huella rotada cae por debajo del umbral; el pipeline bloquea el empaquetado y el deploy.",
                "FAILED"
            ),
            new CicdDtos.CicdScenarioDto(
                "FAIL_FRONTEND_TYPECHECK",
                "Fallo en TypeScript / Vue Build",
                "Simula un error estático en vue-tsc --noEmit durante el job frontend; aborta los jobs dependientes del backend.",
                "FAILED"
            ),
            new CicdDtos.CicdScenarioDto(
                "FAIL_SMOKE_TEST",
                "Fallo en Smoke Test del Fat JAR",
                "Frontend y tests unitarios pasan, pero el arranque simulado de java -jar falla el health-check antes de liberar el artefacto CD.",
                "FAILED"
            )
        );

        List<CicdDtos.WorkflowDefinitionDto> workflows = List.of(
            new CicdDtos.WorkflowDefinitionDto(
                ".github/workflows/ci.yml",
                "FingerLab CI — Build, SQLite Tests & Fat JAR Smoke Test",
                "push (main) · pull_request (main) · workflow_dispatch",
                loadWorkflowYaml("ci.yml")
            ),
            new CicdDtos.WorkflowDefinitionDto(
                ".github/workflows/release.yml",
                "FingerLab Release CD — GitHub Release & SHA-256 Checksum",
                "tags (v*) · workflow_dispatch",
                loadWorkflowYaml("release.yml")
            )
        );

        return new CicdDtos.CicdMetadataDto(
            true,
            "Simulador académico local (Mock CI/CD): reproduce exactamente las etapas de .github/workflows/ci.yml y release.yml sin depender de runners externos, combinando métricas reales del motor SourceAFIS y SQLite local.",
            scenarios,
            workflows
        );
    }

    @Transactional(readOnly = true)
    public List<CicdDtos.CicdRunDto> listRuns() {
        return runRepository.findAllByOrderByRunNumberDesc().stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public CicdDtos.CicdRunDto getRun(Long id) {
        MockCicdRunEntity entity = runRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Ejecución CI/CD no encontrada: " + id));
        return toDto(entity);
    }

    @Transactional
    public CicdDtos.CicdRunDto triggerRun(CicdDtos.TriggerCicdRequest req) {
        String pipelineType = normalize(req != null ? req.pipelineType() : null, "CI");
        String triggerEvent = normalize(req != null ? req.triggerEvent() : null,
            "RELEASE_CD".equalsIgnoreCase(pipelineType) ? "tag_release" : "push");
        String branchOrTag = normalize(req != null ? req.branchOrTag() : null,
            "RELEASE_CD".equalsIgnoreCase(pipelineType) ? "v0.1.0" : "main");
        String scenario = normalize(req != null ? req.scenario() : null, "GREEN_PASS");
        String triggeredBy = normalize(req != null ? req.triggeredBy() : null, "profesor-evaluador");
        String commitMessage = normalize(req != null ? req.commitMessage() : null,
            "RELEASE_CD".equalsIgnoreCase(pipelineType)
                ? "release: publish FingerLab single-JAR " + branchOrTag
                : "feat(lab): verify SourceAFIS pipeline & dark UI");

        int nextRunNumber = runRepository.findMaxRunNumber() + 1;
        String seedText = nextRunNumber + "|" + branchOrTag + "|" + scenario + "|" + Instant.now();
        String fullHash = ImageCodecUtils.sha256(seedText.getBytes(StandardCharsets.UTF_8));
        String shortSha = fullHash.substring(0, 7);

        // Collect real local SQLite + SourceAFIS telemetry to make the mock logs authentic & verifiable
        long datasetCount = datasetRepository.count();
        long sampleCount = sampleRepository.count();
        long augCount = sampleRepository.countByAugmentedTrue();
        BiometricProbeResult probeResult = runRealLocalSanityProbe();

        List<CicdDtos.CicdStageDto> stages = buildSimulatedStages(
            pipelineType, branchOrTag, shortSha, scenario, datasetCount, sampleCount, augCount, probeResult);

        boolean failed = stages.stream().anyMatch(s -> "FAILED".equals(s.status()));
        long totalDurationMs = stages.stream().mapToLong(CicdDtos.CicdStageDto::durationMs).sum();

        String artifactName = failed ? null : ("RELEASE_CD".equalsIgnoreCase(pipelineType)
            ? "fingerlab-" + branchOrTag.replaceAll("^v", "") + ".jar"
            : "fingerlab-0.1.0.jar");
        String artifactSha = failed ? null : ImageCodecUtils.sha256((fullHash + "|jar").getBytes(StandardCharsets.UTF_8));

        MockCicdRunEntity entity = new MockCicdRunEntity();
        entity.setRunNumber(nextRunNumber);
        entity.setPipelineType(pipelineType.toUpperCase());
        entity.setTriggerEvent(triggerEvent);
        entity.setBranchOrTag(branchOrTag);
        entity.setCommitSha(shortSha);
        entity.setCommitMessage(commitMessage);
        entity.setScenario(scenario.toUpperCase());
        entity.setStatus(failed ? "FAILED" : "PASSED");
        entity.setDurationMs(totalDurationMs);
        entity.setArtifactName(artifactName);
        entity.setArtifactSha256(artifactSha);
        entity.setTriggeredBy(triggeredBy);
        entity.setStagesJson(serializeStages(stages));

        entity = runRepository.save(entity);
        return toDto(entity);
    }

    @Transactional
    public void deleteRun(Long id) {
        if (!runRepository.existsById(id)) {
            throw new NoSuchElementException("Ejecución CI/CD no encontrada: " + id);
        }
        runRepository.deleteById(id);
    }

    @Transactional
    public void clearAllRuns() {
        runRepository.deleteAll();
    }

    private List<CicdDtos.CicdStageDto> buildSimulatedStages(
            String pipelineType,
            String branchOrTag,
            String shortSha,
            String scenario,
            long datasetCount,
            long sampleCount,
            long augCount,
            BiometricProbeResult probe) {

        List<CicdDtos.CicdStageDto> stages = new ArrayList<>();
        boolean isRelease = "RELEASE_CD".equalsIgnoreCase(pipelineType);
        boolean failFrontend = "FAIL_FRONTEND_TYPECHECK".equalsIgnoreCase(scenario);
        boolean failBiometric = "FAIL_BIOMETRIC_TEST".equalsIgnoreCase(scenario);
        boolean failSmoke = "FAIL_SMOKE_TEST".equalsIgnoreCase(scenario);

        // Stage 1: Checkout & Environment
        stages.add(new CicdDtos.CicdStageDto(
            1,
            "checkout",
            "Checkout & Toolchain Setup",
            "runner-mock",
            "PASSED",
            620,
            "Git ref " + branchOrTag + " @ " + shortSha + " · Node 22 + Java 21 Temurin",
            List.of(
                "[MOCK RUNNER] Starting ubuntu-latest simulated worker",
                "$ git checkout " + branchOrTag + " (" + shortSha + ")",
                "$ node -v -> v22.23.2 | npm -v -> 10.9.8",
                "$ java -version -> OpenJDK Temurin 21.0.12 LTS",
                "Gradle & npm dependency caches restored (HIT)"
            )
        ));

        // Stage 2: Frontend Vue + PrimeVue Build
        if (failFrontend) {
            stages.add(new CicdDtos.CicdStageDto(
                2,
                "frontend-build",
                "Frontend Typecheck & Vite Build",
                "frontend",
                "FAILED",
                1840,
                "Error de tipado simulado en vue-tsc --noEmit (AugmentationView.vue)",
                List.of(
                    "$ cd frontend && npm ci --prefer-offline",
                    "$ npm run build:check",
                    "> vue-tsc --noEmit && vite build",
                    "src/views/AugmentationView.vue(142,19): error TS2345: Argument of type 'string | null' is not assignable to parameter of type 'number'.",
                    "Process completed with exit code 2 — Quality Gate blocked downstream jobs."
                )
            ));
        } else {
            stages.add(new CicdDtos.CicdStageDto(
                2,
                "frontend-build",
                "Frontend Typecheck & Vite Build",
                "frontend",
                "PASSED",
                2150,
                "vue-tsc 0 errores · bundle Vue 3 + PrimeVue 4 generado (dist/)",
                List.of(
                    "$ cd frontend && npm ci --prefer-offline",
                    "$ npm run build:check",
                    "> vue-tsc --noEmit (0 errors)",
                    "> vite build (dark-lab Aura theme · code-split routes)",
                    "dist/index.html 0.85 kB | dist/assets/index.js 445 kB (gzip 112 kB)",
                    "Uploaded artifact: frontend-dist"
                )
            ));
        }

        // Stage 3: Backend Unit, SourceAFIS & SQLite Integration Tests
        if (failFrontend) {
            stages.add(skippedStage(3, "backend-tests", "Backend, SourceAFIS & SQLite Tests", "backend-and-jar",
                "Omitido porque el job frontend falló"));
        } else if (failBiometric) {
            stages.add(new CicdDtos.CicdStageDto(
                3,
                "backend-tests",
                "Backend, SourceAFIS & SQLite Tests",
                "backend-and-jar",
                "FAILED",
                3420,
                "Fallo simulado en FingerprintAugmentationServiceTests.rotationRetainsHighBiometricSimilarity",
                List.of(
                    "$ ./gradlew check -PusePrebuiltFrontend=true --no-daemon",
                    "> Task :compileJava UP-TO-DATE",
                    "SourceAfisEngineServiceTests > extractsTemplateAndMinutiaeFromRealFingerprint PASSED",
                    "SourceAfisEngineServiceTests > comparesGenuineAndImpostorPairsWithTransparencyGraph PASSED",
                    "FingerprintAugmentationServiceTests > rotationRetainsHighBiometricSimilarity FAILED",
                    "  org.opentest4j.AssertionFailedError: Expecting actual: 12.40 to be greater than: 40.0",
                    "Quality Gate FAILED: 1 biometric regression detected. Packaging & CD Release aborted."
                )
            ));
        } else {
            stages.add(new CicdDtos.CicdStageDto(
                3,
                "backend-tests",
                "Backend, SourceAFIS & SQLite Tests",
                "backend-and-jar",
                "PASSED",
                probe.durationMs() + 2890,
                String.format("Todas las suites PASSED · Sonda real SourceAFIS: %s", probe.headline()),
                List.of(
                    "$ ./gradlew check -PusePrebuiltFrontend=true --no-daemon",
                    "SourceAfisEngineServiceTests (3/3) PASSED",
                    "FingerprintAugmentationServiceTests (3/3) PASSED",
                    "FingerLabIntegrationTests (SQLite in-memory E2E) PASSED",
                    "SpaForwardControllerTests (SPA deep routes) PASSED",
                    "HuellaBusquedaControllerTests (Legacy /api/huella/buscar) PASSED",
                    "[LIVE LOCAL PROBE] SQLite inventario actual: " + datasetCount + " datasets, " + sampleCount + " muestras (" + augCount + " aumentadas)",
                    "[LIVE LOCAL PROBE] " + probe.detailLine()
                )
            ));
        }

        // Stage 4: Single Fat JAR Packaging
        if (failFrontend || failBiometric) {
            stages.add(skippedStage(4, "package-jar", "Package Single Spring Boot Fat JAR", "backend-and-jar",
                "Omitido por fallo en etapa previa"));
        } else {
            stages.add(new CicdDtos.CicdStageDto(
                4,
                "package-jar",
                "Package Single Spring Boot Fat JAR",
                "backend-and-jar",
                "PASSED",
                1480,
                "fingerlab-0.1.0.jar (~93.6 MB) con Vue SPA embebido en BOOT-INF/classes/static/",
                List.of(
                    "$ ./gradlew bootJar -PusePrebuiltFrontend=true --no-daemon",
                    "> Task :processResources (embedding frontend/dist -> static/)",
                    "> Task :bootJar",
                    "Generated single executable artifact: build/libs/fingerlab-0.1.0.jar",
                    "Verified BOOT-INF/classes/static/index.html & SQLite driver inside JAR"
                )
            ));
        }

        // Stage 5: Live Fat JAR Smoke Test
        if (failFrontend || failBiometric) {
            stages.add(skippedStage(5, "smoke-test", "Runnable Fat JAR Smoke Test", "backend-and-jar",
                "Omitido por fallo en etapa previa"));
        } else if (failSmoke) {
            stages.add(new CicdDtos.CicdStageDto(
                5,
                "smoke-test",
                "Runnable Fat JAR Smoke Test",
                "backend-and-jar",
                "FAILED",
                2650,
                "Timeout simulado esperando HTTP 200 en /api/lab/health",
                List.of(
                    "$ java -jar build/libs/fingerlab-0.1.0.jar --server.port=18086 --fingerlab.db.path=/tmp/ci.db &",
                    "$ curl -sf http://127.0.0.1:18086/api/lab/health",
                    "curl: (7) Failed to connect to 127.0.0.1 port 18086: Connection refused (simulated port conflict)",
                    "Smoke test FAILED after 30s — artifact rejected before CD promotion."
                )
            ));
        } else {
            stages.add(new CicdDtos.CicdStageDto(
                5,
                "smoke-test",
                "Runnable Fat JAR Smoke Test",
                "backend-and-jar",
                "PASSED",
                1320,
                "GET /api/lab/health (200 UP) · GET / (Vue SPA) · SQLite inicializado",
                List.of(
                    "$ java -jar build/libs/fingerlab-0.1.0.jar --server.port=18086 --fingerlab.db.path=/tmp/ci.db &",
                    "GET /api/lab/health -> 200 OK {\"status\":\"UP\",\"engine\":\"SourceAFIS 3.18.1\"}",
                    "GET / -> 200 OK (FingerLab dark-lab SPA)",
                    "GET /cicd -> 200 OK (SpaForwardController -> index.html)",
                    "GET /api/lab/overview -> 200 OK (SQLite WAL ready)"
                )
            ));
        }

        // Stage 6: CD Artifact / Release Publication
        if (failFrontend || failBiometric || failSmoke) {
            stages.add(skippedStage(6, "cd-publish",
                isRelease ? "Publish GitHub Release (CD)" : "Upload CI JAR Artifact",
                isRelease ? "release" : "backend-and-jar",
                "Despliegue bloqueado por fallo en CI"));
        } else {
            stages.add(new CicdDtos.CicdStageDto(
                6,
                "cd-publish",
                isRelease ? "Publish GitHub Release (CD)" : "Upload CI JAR Artifact",
                isRelease ? "release" : "backend-and-jar",
                "PASSED",
                790,
                isRelease
                    ? "Release simulado " + branchOrTag + " publicado con fingerlab.jar + sha256"
                    : "Artefacto fingerlab-0.1.0.jar + reporte JUnit listos para descarga",
                isRelease
                    ? List.of(
                        "$ sha256sum release-dist/fingerlab.jar > release-dist/fingerlab.jar.sha256",
                        "[MOCK CD] Creating GitHub Release tag " + branchOrTag,
                        "[MOCK CD] Attached fingerlab.jar & fingerlab.jar.sha256",
                        "Pipeline CD completed successfully (simulated)."
                    )
                    : List.of(
                        "[MOCK CI] Uploaded junit-test-report (retention: 7d)",
                        "[MOCK CI] Uploaded fingerlab-jar -> fingerlab-0.1.0.jar (retention: 14d)",
                        "Pipeline CI completed successfully (simulated)."
                    )
            ));
        }

        return stages;
    }

    private BiometricProbeResult runRealLocalSanityProbe() {
        long start = System.nanoTime();
        try {
            byte[] img1 = new ClassPathResource("datasets/starter/101_1.png").getContentAsByteArray();
            byte[] img2 = new ClassPathResource("datasets/starter/101_2.png").getContentAsByteArray();
            var t1 = engineService.extract(img1, 500.0);
            var t2 = engineService.extract(img2, 500.0);
            var match = engineService.compareDetailed(t1.templateBytes(), t2.templateBytes(), 40.0);
            long ms = Math.max(1L, (System.nanoTime() - start) / 1_000_000L);
            return new BiometricProbeResult(
                ms,
                String.format("101_1 vs 101_2 = %.1f (%d pares, %d ms)", match.score(), match.matchedMinutiaeCount(), ms),
                String.format("SourceAFIS 3.18.1 real check: 101_1 (%d min) vs 101_2 (%d min) -> score=%.2f matched=%s (%d pairs in %d ms)",
                    t1.minutiaCount(), t2.minutiaCount(), match.score(), match.matched(), match.matchedMinutiaeCount(), ms)
            );
        } catch (Exception e) {
            return new BiometricProbeResult(1L, "Sanity probe omitida", "Local probe fallback: " + e.getMessage());
        }
    }

    private CicdDtos.CicdStageDto skippedStage(int order, String key, String name, String job, String reason) {
        return new CicdDtos.CicdStageDto(
            order, key, name, job, "SKIPPED", 0, reason, List.of("[SKIPPED] " + reason)
        );
    }

    private String loadWorkflowYaml(String fileName) {
        Path diskPath = Path.of(".github", "workflows", fileName);
        if (Files.exists(diskPath)) {
            try {
                return Files.readString(diskPath, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // fall through to classpath
            }
        }
        ClassPathResource res = new ClassPathResource("workflows/" + fileName);
        if (res.exists()) {
            try (InputStream is = res.getInputStream()) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // fall through
            }
        }
        return "# Workflow " + fileName + " no disponible en recursos locales";
    }

    private CicdDtos.CicdRunDto toDto(MockCicdRunEntity e) {
        return new CicdDtos.CicdRunDto(
            e.getId(),
            e.getRunNumber(),
            e.getPipelineType(),
            e.getTriggerEvent(),
            e.getBranchOrTag(),
            e.getCommitSha(),
            e.getCommitMessage(),
            e.getScenario(),
            e.getStatus(),
            e.getDurationMs(),
            e.getArtifactName(),
            e.getArtifactSha256(),
            e.getTriggeredBy(),
            true,
            parseStages(e.getStagesJson()),
            e.getCreatedAt()
        );
    }

    private String serializeStages(List<CicdDtos.CicdStageDto> stages) {
        try {
            return objectMapper.writeValueAsString(stages);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Error serializando etapas CI/CD", e);
        }
    }

    private List<CicdDtos.CicdStageDto> parseStages(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<CicdDtos.CicdStageDto>>() {});
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private static String normalize(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private record BiometricProbeResult(long durationMs, String headline, String detailLine) {}
}
