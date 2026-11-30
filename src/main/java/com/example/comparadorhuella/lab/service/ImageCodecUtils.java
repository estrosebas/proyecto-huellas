package com.example.comparadorhuella.lab.service;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

import javax.imageio.ImageIO;

public final class ImageCodecUtils {

    private ImageCodecUtils() {}

    public static byte[] decodeBase64(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("La imagen en Base64 es requerida");
        }
        String trimmed = input.trim();
        if (trimmed.startsWith("data:")) {
            int comma = trimmed.indexOf(',');
            if (comma < 0 || comma == trimmed.length() - 1) {
                throw new IllegalArgumentException("Data URL de imagen inválida");
            }
            trimmed = trimmed.substring(comma + 1);
        }
        return Base64.getDecoder().decode(trimmed);
    }

    public static String toPngDataUrl(byte[] pngBytes) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes);
    }

    public static BufferedImage readBufferedImage(byte[] rawBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new IllegalArgumentException("Los bytes de la imagen están vacíos");
        }
        try (ByteArrayInputStream bais = new ByteArrayInputStream(rawBytes)) {
            BufferedImage image = ImageIO.read(bais);
            if (image == null) {
                throw new IllegalArgumentException("No se pudo decodificar la imagen de huella");
            }
            return image;
        } catch (IOException e) {
            throw new IllegalArgumentException("Error al decodificar la imagen de huella", e);
        }
    }

    public static BufferedImage toGrayscale(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_BYTE_GRAY) {
            return source;
        }
        BufferedImage gray = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return gray;
    }

    public static byte[] encodePng(BufferedImage image) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", baos)) {
                throw new IllegalStateException("No se encontró un codificador PNG disponible");
            }
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Error al codificar imagen a PNG", e);
        }
    }

    public static NormalizedImage normalizeToPng(byte[] rawBytes) {
        BufferedImage decoded = readBufferedImage(rawBytes);
        BufferedImage gray = toGrayscale(decoded);
        byte[] png = encodePng(gray);
        return new NormalizedImage(gray.getWidth(), gray.getHeight(), png, sha256(png));
    }

    public static String detectFormat(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "PNG";
        }
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
        return switch (ext) {
            case "TIFF" -> "TIF";
            case "JPG" -> "JPEG";
            default -> ext.length() > 16 ? ext.substring(0, 16) : ext;
        };
    }

    public static String sha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    public record NormalizedImage(int width, int height, byte[] pngBytes, String sha256) {}
}
