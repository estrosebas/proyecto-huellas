package com.example.comparadorhuella.lab.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.springframework.stereotype.Service;

import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.model.AugmentationPreset;

@Service
public class FingerprintAugmentationService {

    public byte[] apply(byte[] sourceImageBytes, AugmentationConfig rawConfig) {
        AugmentationConfig cfg = (rawConfig == null ? AugmentationConfig.identity() : rawConfig).normalized();
        BufferedImage img = ImageCodecUtils.toGrayscale(ImageCodecUtils.readBufferedImage(sourceImageBytes));
        int bg = estimateBorderGray(img);

        if (cfg.cropPercent() > 0.5) {
            img = applyCrop(img, cfg.cropPercent());
        }

        if (Math.abs(cfg.scaleFactor() - 1.0) > 0.01) {
            img = applyScale(img, cfg.scaleFactor(), bg);
        }

        if (cfg.flipHorizontal() || cfg.flipVertical()) {
            img = applyFlip(img, cfg.flipHorizontal(), cfg.flipVertical());
        }

        if (Math.abs(cfg.rotationDegrees()) > 0.01) {
            img = applyRotation(img, cfg.rotationDegrees(), bg, cfg.preserveCanvasSize());
        }

        if (cfg.ridgeMorphology() != 0) {
            img = applyMorphology(img, cfg.ridgeMorphology());
        }

        if (cfg.blurRadius() > 0.05) {
            img = applyGaussianBlur(img, cfg.blurRadius());
        }

        if (cfg.occlusionPercent() > 0.5) {
            img = applyOcclusion(img, cfg.occlusionPercent(), bg);
        }

        if (Math.abs(cfg.brightnessDelta()) > 0.5
                || Math.abs(cfg.contrastFactor() - 1.0) > 0.02
                || cfg.invertTone()
                || cfg.noiseSigma() > 0.5) {
            img = applyToneAndNoise(img, cfg);
        }

        return ImageCodecUtils.encodePng(img);
    }

    public List<AugmentationPreset> listPresets() {
        return List.of(
            new AugmentationPreset("rot-15", "Rotación +15°", "Geometría",
                "Desalineación moderada típica de captura natural",
                new AugmentationConfig(15, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("rot-neg-30", "Rotación -30°", "Geometría",
                "Giro antihorario pronunciado del dedo sobre el sensor",
                new AugmentationConfig(-30, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("rot-45", "Rotación +45°", "Geometría",
                "Giro diagonal fuerte para probar invariancia rotacional",
                new AugmentationConfig(45, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("rot-90", "Rotación 90°", "Geometría",
                "Rotación ortogonal de un cuarto de vuelta",
                new AugmentationConfig(90, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, false)),
            new AugmentationPreset("rot-180", "Rotación 180°", "Geometría",
                "Huella completamente invertida boca abajo",
                new AugmentationConfig(180, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("rot-270", "Rotación 270°", "Geometría",
                "Rotación ortogonal de tres cuartos de vuelta",
                new AugmentationConfig(270, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, false)),
            new AugmentationPreset("flip-h", "Espejo horizontal", "Simetría",
                "Reflexión izquierda-derecha; rompe quiralidad de minucias",
                new AugmentationConfig(0, true, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("flip-v", "Espejo vertical", "Simetría",
                "Reflexión arriba-abajo; altera orientación relativa de crestas",
                new AugmentationConfig(0, false, true, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("invert-tone", "Invertir tonos (negativo)", "Tonalidad",
                "Invierte crestas oscuras y valles claros (255 - I)",
                new AugmentationConfig(0, false, false, true, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("rot-90-invert", "Rotar 90° + Negativo", "Combinada",
                "Combina giro ortogonal e inversión de polaridad tonal",
                new AugmentationConfig(90, false, false, true, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, false)),
            new AugmentationPreset("blur-optical", "Desenfoque óptico", "Degradación",
                "Suavizado gaussiano σ=1.5 simulando lente sucia o desenfoque",
                new AugmentationConfig(0, false, false, false, 0, 1.0, 1.5, 0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("noise-sensor", "Ruido de sensor", "Degradación",
                "Ruido gaussiano aditivo σ=22 típico de sensores capacitivos baratos",
                new AugmentationConfig(0, false, false, false, 0, 1.0, 0, 22.0, 0, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("dry-finger", "Dedo seco", "Biométrica",
                "Erosión morfológica que adelgaza crestas oscuras y genera cortes",
                new AugmentationConfig(0, false, false, false, 10, 0.9, 0, 0, -1, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("wet-finger", "Dedo húmedo", "Biométrica",
                "Dilatación morfológica que engrosa crestas y reduce valles",
                new AugmentationConfig(0, false, false, false, -10, 1.15, 0, 0, 1, 0, 0, 1.0, 42L, true)),
            new AugmentationPreset("partial-crop", "Contacto parcial (25%)", "Degradación",
                "Recorte periférico reduciendo el área efectiva de contacto",
                new AugmentationConfig(0, false, false, false, 0, 1.0, 0, 0, 0, 25, 0, 1.0, 42L, true)),
            new AugmentationPreset("occlusion-scar", "Oclusión / cicatriz (20%)", "Degradación",
                "Parche de pérdida de señal sobre el centro-lateral de la huella",
                new AugmentationConfig(0, false, false, false, 0, 1.0, 0, 0, 0, 0, 20, 1.0, 42L, true)),
            new AugmentationPreset("scale-mismatch", "Desajuste DPI (1.15x)", "Geometría",
                "Escalado sin recalibrar DPI para medir tolerancia métrica",
                new AugmentationConfig(0, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.15, 42L, true))
        );
    }

    private int estimateBorderGray(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        WritableRaster raster = img.getRaster();
        int[] samples = new int[(w + h) * 2];
        int idx = 0;
        for (int x = 0; x < w; x++) {
            samples[idx++] = raster.getSample(x, 0, 0);
            samples[idx++] = raster.getSample(x, h - 1, 0);
        }
        for (int y = 0; y < h; y++) {
            samples[idx++] = raster.getSample(0, y, 0);
            samples[idx++] = raster.getSample(w - 1, y, 0);
        }
        Arrays.sort(samples, 0, idx);
        return samples[idx / 2];
    }

    private BufferedImage applyCrop(BufferedImage src, double cropPercent) {
        int w = src.getWidth();
        int h = src.getHeight();
        double ratio = cropPercent / 100.0;
        int dx = (int) Math.round(w * ratio * 0.5);
        int dy = (int) Math.round(h * ratio * 0.5);
        int newW = Math.max(32, w - 2 * dx);
        int newH = Math.max(32, h - 2 * dy);
        BufferedImage sub = new BufferedImage(newW, newH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = sub.createGraphics();
        try {
            g.drawImage(src, 0, 0, newW, newH, dx, dy, dx + newW, dy + newH, null);
        } finally {
            g.dispose();
        }
        return sub;
    }

    private BufferedImage applyScale(BufferedImage src, double scale, int bg) {
        int newW = Math.max(32, (int) Math.round(src.getWidth() * scale));
        int newH = Math.max(32, (int) Math.round(src.getHeight() * scale));
        BufferedImage dst = new BufferedImage(newW, newH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = dst.createGraphics();
        try {
            g.setColor(new Color(bg, bg, bg));
            g.fillRect(0, 0, newW, newH);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, newW, newH, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private BufferedImage applyFlip(BufferedImage src, boolean flipH, boolean flipV) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = dst.createGraphics();
        try {
            AffineTransform tx = new AffineTransform();
            tx.translate(flipH ? w : 0, flipV ? h : 0);
            tx.scale(flipH ? -1 : 1, flipV ? -1 : 1);
            g.drawImage(src, tx, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private BufferedImage applyRotation(BufferedImage src, double degrees, int bg, boolean preserveCanvasSize) {
        int w = src.getWidth();
        int h = src.getHeight();
        double rad = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(rad));
        double cos = Math.abs(Math.cos(rad));

        int outW = preserveCanvasSize ? w : (int) Math.ceil(w * cos + h * sin);
        int outH = preserveCanvasSize ? h : (int) Math.ceil(h * cos + w * sin);

        BufferedImage dst = new BufferedImage(outW, outH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = dst.createGraphics();
        try {
            g.setColor(new Color(bg, bg, bg));
            g.fillRect(0, 0, outW, outH);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            AffineTransform tx = new AffineTransform();
            tx.translate(outW / 2.0, outH / 2.0);
            tx.rotate(rad);
            tx.translate(-w / 2.0, -h / 2.0);
            g.drawImage(src, tx, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private BufferedImage applyMorphology(BufferedImage src, int iterations) {
        boolean dryThinRidges = iterations < 0; // dark ridges become thinner via local MAX filter
        int steps = Math.abs(iterations);
        BufferedImage current = src;
        for (int s = 0; s < steps; s++) {
            int w = current.getWidth();
            int h = current.getHeight();
            BufferedImage next = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
            WritableRaster in = current.getRaster();
            WritableRaster out = next.getRaster();

            for (int y = 0; y < h; y++) {
                int y0 = Math.max(0, y - 1);
                int y1 = Math.min(h - 1, y + 1);
                for (int x = 0; x < w; x++) {
                    int x0 = Math.max(0, x - 1);
                    int x1 = Math.min(w - 1, x + 1);
                    int acc = dryThinRidges ? 0 : 255;
                    for (int ny = y0; ny <= y1; ny++) {
                        for (int nx = x0; nx <= x1; nx++) {
                            int v = in.getSample(nx, ny, 0);
                            acc = dryThinRidges ? Math.max(acc, v) : Math.min(acc, v);
                        }
                    }
                    out.setSample(x, y, 0, acc);
                }
            }
            current = next;
        }
        return current;
    }

    private BufferedImage applyGaussianBlur(BufferedImage src, double sigma) {
        int radius = Math.max(1, (int) Math.ceil(sigma * 2.5));
        float[] kernel = new float[radius * 2 + 1];
        double sum = 0.0;
        double twoSigmaSq = 2.0 * sigma * sigma;
        for (int i = -radius; i <= radius; i++) {
            double v = Math.exp(-(i * i) / twoSigmaSq);
            kernel[i + radius] = (float) v;
            sum += v;
        }
        for (int i = 0; i < kernel.length; i++) {
            kernel[i] /= (float) sum;
        }

        int w = src.getWidth();
        int h = src.getHeight();
        WritableRaster in = src.getRaster();
        float[] horiz = new float[w * h];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float acc = 0f;
                for (int k = -radius; k <= radius; k++) {
                    int sx = Math.max(0, Math.min(w - 1, x + k));
                    acc += in.getSample(sx, y, 0) * kernel[k + radius];
                }
                horiz[y * w + x] = acc;
            }
        }

        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        WritableRaster out = dst.getRaster();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float acc = 0f;
                for (int k = -radius; k <= radius; k++) {
                    int sy = Math.max(0, Math.min(h - 1, y + k));
                    acc += horiz[sy * w + x] * kernel[k + radius];
                }
                out.setSample(x, y, 0, clampByte(Math.round(acc)));
            }
        }
        return dst;
    }

    private BufferedImage applyOcclusion(BufferedImage src, double occlusionPercent, int bg) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = dst.createGraphics();
        try {
            g.drawImage(src, 0, 0, null);
            double frac = Math.sqrt(occlusionPercent / 100.0);
            int patchW = Math.max(12, (int) Math.round(w * frac));
            int patchH = Math.max(12, (int) Math.round(h * frac));
            int px = (int) Math.round((w - patchW) * 0.58);
            int py = (int) Math.round((h - patchH) * 0.45);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(bg, bg, bg));
            g.fillOval(px, py, patchW, patchH);
        } finally {
            g.dispose();
        }
        return dst;
    }

    private BufferedImage applyToneAndNoise(BufferedImage src, AugmentationConfig cfg) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        WritableRaster in = src.getRaster();
        WritableRaster out = dst.getRaster();
        Random rng = cfg.noiseSigma() > 0.5 ? new Random(cfg.noiseSeed()) : null;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double val = in.getSample(x, y, 0);
                val = ((val - 128.0) * cfg.contrastFactor()) + 128.0 + cfg.brightnessDelta();
                if (cfg.invertTone()) {
                    val = 255.0 - val;
                }
                if (rng != null) {
                    val += rng.nextGaussian() * cfg.noiseSigma();
                }
                out.setSample(x, y, 0, clampByte((int) Math.round(val)));
            }
        }
        return dst;
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
