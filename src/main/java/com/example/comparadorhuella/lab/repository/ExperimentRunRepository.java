package com.example.comparadorhuella.lab.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.lab.entity.ExperimentRunEntity;

@Repository
public interface ExperimentRunRepository extends JpaRepository<ExperimentRunEntity, Long> {

    List<ExperimentRunEntity> findAllByOrderByCreatedAtDesc();

    List<ExperimentRunEntity> findTop15ByOrderByCreatedAtDesc();
}
