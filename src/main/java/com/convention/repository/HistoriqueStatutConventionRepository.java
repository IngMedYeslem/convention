package com.convention.repository;

import com.convention.domain.HistoriqueStatutConventionEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HistoriqueStatutConventionRepository extends JpaRepository<HistoriqueStatutConventionEntity, Long> {
    List<HistoriqueStatutConventionEntity> findByConventionIdOrderByDateActionAscIdAsc(Long conventionId);

    void deleteByConventionId(Long conventionId);
}
