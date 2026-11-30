package com.example.comparadorhuella.lab.model;

import java.util.List;

public record TemplateInspection(
    String version,
    int templateWidth,
    int templateHeight,
    int imageWidth,
    int imageHeight,
    double dpi,
    int templateByteSize,
    int templateMemoryBytes,
    int minutiaCount,
    int endingCount,
    int bifurcationCount,
    long extractionTimeMs,
    List<MinutiaPoint> minutiae,
    byte[] templateBytes,
    byte[] normalizedPngBytes,
    String sha256
) {}
