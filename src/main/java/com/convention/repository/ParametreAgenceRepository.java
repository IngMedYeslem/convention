package com.convention.repository;

import com.convention.domain.ParametreAgenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ParametreAgenceRepository extends JpaRepository<ParametreAgenceEntity, Long> {}
