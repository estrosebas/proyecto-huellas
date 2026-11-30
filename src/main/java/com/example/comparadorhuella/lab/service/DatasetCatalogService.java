package com.example.comparadorhuella.lab.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.example.comparadorhuella.lab.entity.DatasetEntity;

@Service
public class DatasetCatalogService {

    public record CatalogDefinition(
        String code,
        String name,
        String description,
        DatasetEntity.SourceType sourceType,
        String downloadUrl,
        String sensorType,
        String resolutionHint,
        int defaultDpi,
        int expectedSamples,
        String licenseInfo
    ) {}

    private static final List<CatalogDefinition> CATALOG = List.of(
        new CatalogDefinition(
            "starter-sourceafis",
            "Starter Pack (SourceAFIS Offline)",
            "Set incluido offline en el JAR con huellas reales de referencia Apache 2.0 (par genuino 101_1/101_2 + impostores 102 y 103).",
            DatasetEntity.SourceType.BUNDLED,
            "classpath:datasets/starter",
            "Optical / WSQ Reference",
            "388×374 – 500×500 px",
            500,
            4,
            "Apache-2.0 (robertvazan/sourceafis-java)"
        ),
        new CatalogDefinition(
            "fvc2004-db1-b",
            "FVC2004 DB1_B (Optical V300)",
            "Dataset público oficial BioLab Univ. Bologna: 10 dedos × 8 impresiones capturadas con sensor óptico CrossMatch V300 con distorsiones fuertes.",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2004/downloads/DB1_B.zip",
            "Optical CrossMatch V300",
            "640×480 px",
            500,
            80,
            "FVC2004 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2004-db2-b",
            "FVC2004 DB2_B (Optical U.are.U 4000)",
            "10 dedos × 8 impresiones en sensor óptico DigitalPersona U.are.U 4000 con variaciones de humedad, presión y rotación.",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2004/downloads/DB2_B.zip",
            "Optical DigitalPersona U.are.U 4000",
            "328×364 px",
            500,
            80,
            "FVC2004 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2004-db3-b",
            "FVC2004 DB3_B (Thermal Sweeping)",
            "10 dedos × 8 impresiones con sensor térmico de barrido Atmel FingerChip (512 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2004/downloads/DB3_B.zip",
            "Thermal Atmel FingerChip",
            "300×480 px",
            512,
            80,
            "FVC2004 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2004-db4-b",
            "FVC2004 DB4_B (SFinGe Synthetic)",
            "10 dedos sintéticos × 8 impresiones generadas con SFinGe v3.0 para benchmarks biométricos reproducibles.",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2004/downloads/DB4_B.zip",
            "Synthetic SFinGe v3.0",
            "288×384 px",
            500,
            80,
            "FVC2004 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2002-db1-b",
            "FVC2002 DB1_B (Optical TouchView II)",
            "Clásico benchmark biométrico de 10 dedos × 8 impresiones capturadas con Identix TouchView II (500 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2002/downloads/DB1_B.zip",
            "Optical Identix TouchView II",
            "388×374 px",
            500,
            80,
            "FVC2002 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2002-db2-b",
            "FVC2002 DB2_B (Optical FX2000)",
            "10 dedos × 8 impresiones de alta densidad con Biometrika FX2000 (569 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2002/downloads/DB2_B.zip",
            "Optical Biometrika FX2000",
            "296×560 px",
            569,
            80,
            "FVC2002 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2002-db3-b",
            "FVC2002 DB3_B (Capacitive 100 SC)",
            "10 dedos × 8 impresiones en sensor capacitivo Precise Biometrics 100 SC (500 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2002/downloads/DB3_B.zip",
            "Capacitive Precise 100 SC",
            "300×300 px",
            500,
            80,
            "FVC2002 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2002-db4-b",
            "FVC2002 DB4_B (SFinGe v2.51)",
            "10 dedos sintéticos × 8 impresiones SFinGe v2.51 (500 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2002/downloads/DB4_B.zip",
            "Synthetic SFinGe v2.51",
            "288×384 px",
            500,
            80,
            "FVC2002 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2000-db1-b",
            "FVC2000 DB1_B (Low-cost Optical)",
            "10 dedos × 8 impresiones de la primera competencia FVC con sensor óptico de bajo costo (500 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2000/downloads/DB1_B.zip",
            "Optical Secure Desktop Scanner",
            "300×300 px",
            500,
            80,
            "FVC2000 Public Research Evaluation Set B"
        ),
        new CatalogDefinition(
            "fvc2000-db4-b",
            "FVC2000 DB4_B (Synthetic Compact)",
            "Dataset compacto (~3.2 MB) con 10 dedos sintéticos × 8 impresiones (240×320 px, 500 DPI).",
            DatasetEntity.SourceType.REMOTE_FVC,
            "http://bias.csr.unibo.it/fvc2000/downloads/DB4_B.zip",
            "Synthetic SFinGe v2.0",
            "240×320 px",
            500,
            80,
            "FVC2000 Public Research Evaluation Set B"
        )
    );

    public List<CatalogDefinition> getCatalog() {
        return CATALOG;
    }

    public Optional<CatalogDefinition> findByCode(String code) {
        return CATALOG.stream().filter(c -> c.code().equalsIgnoreCase(code)).findFirst();
    }
}
