package com.example.comparadorhuella.lab.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.DiagnosticLayersResult;
import com.example.comparadorhuella.lab.model.TemplateInspection;

class SourceAfisEngineServiceTests {

    private final SourceAfisEngineService engine = new SourceAfisEngineService();

    private byte[] loadStarter(String name) throws IOException {
        return new ClassPathResource("datasets/starter/" + name).getContentAsByteArray();
    }

    @Test
    void extractsTemplateAndMinutiaeFromRealFingerprint() throws IOException {
        TemplateInspection inspection = engine.extract(loadStarter("101_1.png"), 500.0);

        assertThat(inspection.imageWidth()).isGreaterThan(100);
        assertThat(inspection.imageHeight()).isGreaterThan(100);
        assertThat(inspection.templateBytes()).isNotEmpty();
        assertThat(inspection.minutiaCount()).isGreaterThan(10);
        assertThat(inspection.endingCount() + inspection.bifurcationCount()).isEqualTo(inspection.minutiaCount());
        assertThat(inspection.minutiae()).hasSize(inspection.minutiaCount());
        assertThat(inspection.sha256()).hasSize(64);
    }

    @Test
    void comparesGenuineAndImpostorPairsWithTransparencyGraph() throws IOException {
        TemplateInspection probe = engine.extract(loadStarter("101_1.png"), 500.0);
        TemplateInspection genuine = engine.extract(loadStarter("101_2.png"), 500.0);
        TemplateInspection impostor = engine.extract(loadStarter("102_1.png"), 500.0);

        DetailedMatchResult genuineMatch = engine.compareDetailed(
            probe.templateBytes(), genuine.templateBytes(), 40.0);
        DetailedMatchResult impostorMatch = engine.compareDetailed(
            probe.templateBytes(), impostor.templateBytes(), 40.0);

        assertThat(genuineMatch.matched()).isTrue();
        assertThat(genuineMatch.score()).isGreaterThan(40.0);
        assertThat(genuineMatch.rootPair()).isNotNull();
        assertThat(genuineMatch.pairs()).isNotEmpty();
        assertThat(genuineMatch.treeEdges()).isNotEmpty();
        assertThat(genuineMatch.breakdown().minutiaCount()).isGreaterThan(0);

        assertThat(impostorMatch.matched()).isFalse();
        assertThat(impostorMatch.score()).isLessThan(40.0);
    }

    @Test
    void extractsDiagnosticTransparencyLayers() throws IOException {
        DiagnosticLayersResult layers = engine.extractDiagnosticLayers(loadStarter("101_1.png"), 500.0);

        assertThat(layers.width()).isGreaterThan(100);
        assertThat(layers.height()).isGreaterThan(100);
        assertThat(layers.layers()).containsKeys("equalized-image", "binarized-image", "inner-mask");
        layers.layers().values().forEach(url -> assertThat(url).startsWith("data:image/png;base64,"));
    }
}
