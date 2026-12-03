package com.convention.repository;

import com.convention.domain.SuspensionConventionEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SuspensionConventionRepository extends JpaRepository<SuspensionConventionEntity, Long> {
    List<SuspensionConventionEntity> findByConventionIdOrderByDateDebutAsc(Long conventionId);

    Optional<SuspensionConventionEntity> findFirstByConventionIdAndDateFinIsNullOrderByDateDebutDesc(Long conventionId);
}
