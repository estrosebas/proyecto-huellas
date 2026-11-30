package com.example.comparadorhuella.lab.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.example.comparadorhuella.lab.entity.MockCicdRunEntity;

@Repository
public interface MockCicdRunRepository extends JpaRepository<MockCicdRunEntity, Long> {

    List<MockCicdRunEntity> findAllByOrderByRunNumberDesc();

    @Query("SELECT COALESCE(MAX(r.runNumber), 0) FROM MockCicdRunEntity r")
    int findMaxRunNumber();
}
