package com.example.comparadorhuella.lab.service;

import java.util.Base64;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.example.comparadorhuella.entity.RoleEntity;
import com.example.comparadorhuella.entity.User;
import com.example.comparadorhuella.lab.dto.CicdDtos;
import com.example.comparadorhuella.lab.entity.DatasetEntity;
import com.example.comparadorhuella.lab.entity.FingerprintSampleEntity;
import com.example.comparadorhuella.lab.model.AugmentationConfig;
import com.example.comparadorhuella.lab.repository.DatasetRepository;
import com.example.comparadorhuella.lab.repository.FingerprintSampleRepository;
import com.example.comparadorhuella.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;

@Component
public class StarterDatasetSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StarterDatasetSeeder.class);

    private final DatasetRepository datasetRepository;
    private final FingerprintSampleRepository sampleRepository;
    private final DatasetManagementService datasetManagementService;
    private final FingerprintAugmentationService augmentationService;
    private final UserRepository userRepository;
    private final MockCicdService mockCicdService;
    private final boolean seedStarter;

    @PersistenceContext
    private EntityManager entityManager;

    public StarterDatasetSeeder(
            DatasetRepository datasetRepository,
            FingerprintSampleRepository sampleRepository,
            DatasetManagementService datasetManagementService,
            FingerprintAugmentationService augmentationService,
            UserRepository userRepository,
            MockCicdService mockCicdService,
            @Value("${fingerlab.seed-starter-dataset:true}") boolean seedStarter) {
        this.datasetRepository = datasetRepository;
        this.sampleRepository = sampleRepository;
        this.datasetManagementService = datasetManagementService;
        this.augmentationService = augmentationService;
        this.userRepository = userRepository;
        this.mockCicdService = mockCicdService;
        this.seedStarter = seedStarter;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedStarter || datasetRepository.count() > 0) {
            return;
        }
        log.info("Seeding FingerLab starter dataset into embedded SQLite...");
        datasetManagementService.importCatalogDataset("starter-sourceafis", null);

        DatasetEntity starter = datasetRepository.findByCode("starter-sourceafis").orElse(null);
        if (starter == null) {
            return;
        }

        List<FingerprintSampleEntity> samples = sampleRepository.findAll();
        FingerprintSampleEntity baseSample = samples.stream()
            .filter(s -> "101".equals(s.getSubjectCode()) && "1".equals(s.getImpressionCode()))
            .findFirst()
            .orElse(null);

        if (baseSample != null) {
            AugmentationConfig rot20 = new AugmentationConfig(
                20, false, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);
            byte[] rotBytes = augmentationService.apply(baseSample.getImageBytes(), rot20);
            datasetManagementService.saveExtractedSample(
                starter,
                baseSample.getSubjectCode(),
                baseSample.getImpressionCode() + "-aug1",
                baseSample.getLabel() + " [rot +20°]",
                "101_1_rot20.png",
                "PNG",
                rotBytes,
                baseSample.getDpi(),
                true,
                baseSample.getId(),
                rot20
            );

            AugmentationConfig flipH = new AugmentationConfig(
                0, true, false, false, 0, 1.0, 0, 0, 0, 0, 0, 1.0, 42L, true);
            byte[] flipBytes = augmentationService.apply(baseSample.getImageBytes(), flipH);
            datasetManagementService.saveExtractedSample(
                starter,
                baseSample.getSubjectCode(),
                baseSample.getImpressionCode() + "-aug2",
                baseSample.getLabel() + " [flipH]",
                "101_1_fliph.png",
                "PNG",
                flipBytes,
                baseSample.getDpi(),
                true,
                baseSample.getId(),
                flipH
            );

            // Seed one demo legacy user so POST /api/huella/buscar also works immediately on SQLite
            if (userRepository.count() == 0) {
                RoleEntity role = new RoleEntity("LAB_SUBJECT");
                entityManager.persist(role);
                User demoUser = new User(
                    "Sujeto",
                    "Demo 101",
                    "sujeto101@fingerlab.local",
                    "00000101",
                    Base64.getEncoder().encodeToString(baseSample.getImageBytes())
                );
                demoUser.setPhoneNumber("999000101");
                demoUser.setRole(User.Role.USER);
                userRepository.save(demoUser);
            }
        }
        if (mockCicdService.listRuns().isEmpty()) {
            mockCicdService.triggerRun(new CicdDtos.TriggerCicdRequest(
                "CI",
                "push",
                "main",
                "chore(init): initial verified FingerLab dark build",
                "GREEN_PASS",
                "fingerlab-bot"
            ));
        }
        log.info("FingerLab starter dataset ready ({} samples).", sampleRepository.count());
    }
}
