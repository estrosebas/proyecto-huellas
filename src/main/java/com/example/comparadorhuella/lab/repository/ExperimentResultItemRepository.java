package com.example.comparadorhuella.lab.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.lab.entity.ExperimentResultItemEntity;

@Repository
public interface ExperimentResultItemRepository extends JpaRepository<ExperimentResultItemEntity, Long> {

    List<ExperimentResultItemEntity> findByExperimentIdOrderByIdAsc(Long experimentId);

    @Modifying
    @Query("DELETE FROM ExperimentResultItemEntity i WHERE i.experiment.id = :experimentId")
    void deleteByExperimentId(@Param("experimentId") Long experimentId);
}
