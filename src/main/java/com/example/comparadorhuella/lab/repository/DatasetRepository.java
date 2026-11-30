package com.example.comparadorhuella.lab.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.lab.entity.DatasetEntity;

@Repository
public interface DatasetRepository extends JpaRepository<DatasetEntity, Long> {

    Optional<DatasetEntity> findByCode(String code);

    boolean existsByCode(String code);

    List<DatasetEntity> findAllByOrderByCreatedAtDesc();
}
