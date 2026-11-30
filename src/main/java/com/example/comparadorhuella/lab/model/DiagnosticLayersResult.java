package com.example.comparadorhuella.lab.model;

import java.util.Map;

public record DiagnosticLayersResult(
    int width,
    int height,
    Map<String, String> layers
) {}
