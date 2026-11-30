package com.example.comparadorhuella.lab.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record AugmentationConfig(
    double rotationDegrees,
    boolean flipHorizontal,
    boolean flipVertical,
    boolean invertTone,
    double brightnessDelta,
    double contrastFactor,
    double blurRadius,
    double noiseSigma,
    int ridgeMorphology,
    double cropPercent,
    double occlusionPercent,
    double scaleFactor,
    long noiseSeed,
    boolean preserveCanvasSize
) {
    public static AugmentationConfig identity() {
        return new AugmentationConfig(0, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);
    }

    public AugmentationConfig normalized() {
        double rot = clamp(rotationDegrees, -360.0, 360.0);
        double bright = clamp(brightnessDelta, -120.0, 120.0);
        double contrast = contrastFactor <= 0 ? 1.0 : clamp(contrastFactor, 0.2, 3.0);
        double blur = clamp(blurRadius, 0.0, 5.0);
        double noise = clamp(noiseSigma, 0.0, 60.0);
        int morph = Math.max(-2, Math.min(2, ridgeMorphology));
        double crop = clamp(cropPercent, 0.0, 45.0);
        double occ = clamp(occlusionPercent, 0.0, 45.0);
        double scale = scaleFactor <= 0 ? 1.0 : clamp(scaleFactor, 0.7, 1.35);
        long seed = noiseSeed == 0L ? 42L : noiseSeed;
        return new AugmentationConfig(
            rot, flipHorizontal, flipVertical, invertTone,
            bright, contrast, blur, noise, morph, crop, occ, scale, seed, preserveCanvasSize
        );
    }

    public String toSummary() {
        AugmentationConfig c = normalized();
        List<String> parts = new ArrayList<>();
        if (Math.abs(c.rotationDegrees) > 0.01) {
            parts.add(String.format(Locale.ROOT, "rot %+.0f°", c.rotationDegrees));
        }
        if (c.flipHorizontal) {
            parts.add("flipH");
        }
        if (c.flipVertical) {
            parts.add("flipV");
        }
        if (c.invertTone) {
            parts.add("invert");
        }
        if (Math.abs(c.scaleFactor - 1.0) > 0.01) {
            parts.add(String.format(Locale.ROOT, "scale %.2fx", c.scaleFactor));
        }
        if (Math.abs(c.brightnessDelta) > 0.5) {
            parts.add(String.format(Locale.ROOT, "bright %+.0f", c.brightnessDelta));
        }
        if (Math.abs(c.contrastFactor - 1.0) > 0.02) {
            parts.add(String.format(Locale.ROOT, "contrast %.2fx", c.contrastFactor));
        }
        if (c.blurRadius > 0.05) {
            parts.add(String.format(Locale.ROOT, "blur %.1f", c.blurRadius));
        }
        if (c.noiseSigma > 0.5) {
            parts.add(String.format(Locale.ROOT, "noise σ%.0f", c.noiseSigma));
        }
        if (c.ridgeMorphology < 0) {
            parts.add("dry " + c.ridgeMorphology);
        } else if (c.ridgeMorphology > 0) {
            parts.add("wet +" + c.ridgeMorphology);
        }
        if (c.cropPercent > 0.5) {
            parts.add(String.format(Locale.ROOT, "crop %.0f%%", c.cropPercent));
        }
        if (c.occlusionPercent > 0.5) {
            parts.add(String.format(Locale.ROOT, "occl %.0f%%", c.occlusionPercent));
        }
        return parts.isEmpty() ? "identity" : String.join(" · ", parts);
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
