package com.example.comparadorhuella.lab.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.DetailedMatchResult;
import com.example.comparadorhuella.lab.model.TemplateInspection;

class FingerprintAugmentationServiceTests {

    private final FingerprintAugmentationService augmentation = new FingerprintAugmentationService();
    private final SourceAfisEngineService engine = new SourceAfisEngineService();

    private byte[] loadProbe() throws IOException {
        return new ClassPathResource("datasets/starter/101_1.png").getContentAsByteArray();
    }

    @Test
    void rotationRetainsHighBiometricSimilarity() throws IOException {
        byte[] original = loadProbe();
        TemplateInspection baseTpl = engine.extract(original, 500.0);

        AugmentationConfig rot90 = new AugmentationConfig(
            90, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, false);
        byte[] rotated = augmentation.apply(original, rot90);
        TemplateInspection rotTpl = engine.extract(rotated, 500.0);

        DetailedMatchResult match = engine.compareDetailed(baseTpl.templateBytes(), rotTpl.templateBytes(), 40.0);
        assertThat(match.matched()).isTrue();
        assertThat(match.score()).isGreaterThan(40.0);
        assertThat(rot90.toSummary()).contains("rot +90°");
    }

    @Test
    void horizontalFlipBreaksChiralityAndDropsMatchScore() throws IOException {
        byte[] original = loadProbe();
        TemplateInspection baseTpl = engine.extract(original, 500.0);

        AugmentationConfig flipH = new AugmentationConfig(
            0, true, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);
        byte[] flipped = augmentation.apply(original, flipH);
        TemplateInspection flipTpl = engine.extract(flipped, 500.0);

        DetailedMatchResult match = engine.compareDetailed(baseTpl.templateBytes(), flipTpl.templateBytes(), 40.0);
        assertThat(match.matched()).isFalse();
        assertThat(match.score()).isLessThan(30.0);
        assertThat(flipH.toSummary()).isEqualTo("flipH");
    }

    @Test
    void toneInversionReversesPixelIntensityAndAllPresetsRunCleanly() throws IOException {
        byte[] original = loadProbe();
        BufferedImage origImg = ImageCodecUtils.toGrayscale(ImageCodecUtils.readBufferedImage(original));
        int origPixel = origImg.getRaster().getSample(origImg.getWidth() / 2, origImg.getHeight() / 2, 0);

        AugmentationConfig inv = new AugmentationConfig(
            0, false, false, true, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);
        byte[] inverted = augmentation.apply(original, inv);
        BufferedImage invImg = ImageCodecUtils.toGrayscale(ImageCodecUtils.readBufferedImage(inverted));
        int invPixel = invImg.getRaster().getSample(invImg.getWidth() / 2, invImg.getHeight() / 2, 0);

        assertThat(invPixel).isEqualTo(255 - origPixel);

        assertThat(augmentation.listPresets()).hasSizeGreaterThanOrEqualTo(15);
        for (var preset : augmentation.listPresets()) {
            byte[] out = augmentation.apply(original, preset.config());
            assertThat(out).isNotEmpty();
        }
    }
}
