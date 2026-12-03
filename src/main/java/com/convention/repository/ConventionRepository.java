package com.convention.repository;

import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.StatutConvention;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@SuppressWarnings("unused")
@Repository
public interface ConventionRepository extends JpaRepository<ConventionEntity, Long>, JpaSpecificationExecutor<ConventionEntity> {
    boolean existsByClientId(Long clientId);
    List<ConventionEntity> findByStatut(StatutConvention statut);

    List<ConventionEntity> findByStatutIn(java.util.Collection<StatutConvention> statuts);

    Long countByStatut(StatutConvention statut);

    Long countByDateSignConvBetween(LocalDate startDate, LocalDate endDate);
}
