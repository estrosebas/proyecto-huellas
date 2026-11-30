package com.example.comparadorhuella.lab.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.lab.entity.FingerprintSampleEntity;

@Repository
public interface FingerprintSampleRepository extends JpaRepository<FingerprintSampleEntity, Long> {

    interface SampleSummaryView {
        Long getId();
        Long getDatasetId();
        String getDatasetCode();
        String getDatasetName();
        String getSubjectCode();
        String getImpressionCode();
        String getLabel();
        String getFileName();
        String getOriginalFormat();
        int getWidth();
        int getHeight();
        int getTemplateWidth();
        int getTemplateHeight();
        double getDpi();
        String getTemplateVersion();
        int getTemplateMemoryBytes();
        int getMinutiaCount();
        int getEndingCount();
        int getBifurcationCount();
        long getExtractionTimeMs();
        boolean isAugmented();
        Long getParentSampleId();
        String getAugmentationSummary();
        String getSha256();
        LocalDateTime getCreatedAt();
    }

    interface SampleTemplateView {
        Long getId();
        Long getDatasetId();
        String getDatasetCode();
        String getSubjectCode();
        String getImpressionCode();
        String getLabel();
        boolean isAugmented();
        Long getParentSampleId();
        String getAugmentationSummary();
        int getMinutiaCount();
        double getDpi();
        byte[] getTemplateBytes();
    }

    long countByDatasetId(Long datasetId);

    long countByDatasetIdAndAugmentedFalse(Long datasetId);

    long countByDatasetIdAndAugmentedTrue(Long datasetId);

    long countByAugmentedTrue();

    long countByAugmentedFalse();

    boolean existsByDatasetIdAndSha256(Long datasetId, String sha256);

    @Query("""
        SELECT
            s.id AS id,
            d.id AS datasetId,
            d.code AS datasetCode,
            d.name AS datasetName,
            s.subjectCode AS subjectCode,
            s.impressionCode AS impressionCode,
            s.label AS label,
            s.fileName AS fileName,
            s.originalFormat AS originalFormat,
            s.width AS width,
            s.height AS height,
            s.templateWidth AS templateWidth,
            s.templateHeight AS templateHeight,
            s.dpi AS dpi,
            s.templateVersion AS templateVersion,
            s.templateMemoryBytes AS templateMemoryBytes,
            s.minutiaCount AS minutiaCount,
            s.endingCount AS endingCount,
            s.bifurcationCount AS bifurcationCount,
            s.extractionTimeMs AS extractionTimeMs,
            s.augmented AS augmented,
            s.parentSampleId AS parentSampleId,
            s.augmentationSummary AS augmentationSummary,
            s.sha256 AS sha256,
            s.createdAt AS createdAt
        FROM FingerprintSampleEntity s
        JOIN s.dataset d
        WHERE (:datasetId IS NULL OR d.id = :datasetId)
          AND (:augmented IS NULL OR s.augmented = :augmented)
          AND (:subjectCode IS NULL OR s.subjectCode = :subjectCode)
          AND (:query IS NULL OR LOWER(s.label) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(s.subjectCode) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(COALESCE(s.augmentationSummary, '')) LIKE LOWER(CONCAT('%', :query, '%')))
        ORDER BY s.createdAt DESC, s.id DESC
        """)
    List<SampleSummaryView> findSummaries(
            @Param("datasetId") Long datasetId,
            @Param("augmented") Boolean augmented,
            @Param("subjectCode") String subjectCode,
            @Param("query") String query);

    @Query("""
        SELECT
            s.id AS id,
            d.id AS datasetId,
            d.code AS datasetCode,
            s.subjectCode AS subjectCode,
            s.impressionCode AS impressionCode,
            s.label AS label,
            s.augmented AS augmented,
            s.parentSampleId AS parentSampleId,
            s.augmentationSummary AS augmentationSummary,
            s.minutiaCount AS minutiaCount,
            s.dpi AS dpi,
            s.templateBytes AS templateBytes
        FROM FingerprintSampleEntity s
        JOIN s.dataset d
        WHERE (:datasetId IS NULL OR d.id = :datasetId)
          AND (:includeAugmented = true OR s.augmented = false)
        ORDER BY s.id ASC
        """)
    List<SampleTemplateView> findTemplatesForSearch(
            @Param("datasetId") Long datasetId,
            @Param("includeAugmented") boolean includeAugmented);

    @Query("""
        SELECT DISTINCT s.subjectCode
        FROM FingerprintSampleEntity s
        WHERE (:datasetId IS NULL OR s.dataset.id = :datasetId)
        ORDER BY s.subjectCode ASC
        """)
    List<String> findDistinctSubjectCodes(@Param("datasetId") Long datasetId);

    @Query("SELECT s FROM FingerprintSampleEntity s WHERE s.parentSampleId = :parentId ORDER BY s.createdAt DESC")
    List<FingerprintSampleEntity> findByParentSampleId(@Param("parentId") Long parentId);

    @Query("SELECT COALESCE(AVG(s.minutiaCount), 0) FROM FingerprintSampleEntity s")
    double findAverageMinutiaCount();

    @Query("SELECT COALESCE(SUM(s.templateMemoryBytes), 0) FROM FingerprintSampleEntity s")
    long findTotalTemplateBytes();

    @Modifying
    @Query("DELETE FROM FingerprintSampleEntity s WHERE s.dataset.id = :datasetId")
    void deleteByDatasetId(@Param("datasetId") Long datasetId);
}
