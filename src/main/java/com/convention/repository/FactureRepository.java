package com.convention.repository;

import com.convention.domain.FactureEntity;
import com.convention.domain.enumeration.StatutFacture;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the FactureEntity entity.
 */
@SuppressWarnings("unused")
@Repository
public interface FactureRepository extends JpaRepository<FactureEntity, Long>, JpaSpecificationExecutor<FactureEntity> {
    boolean existsByClientId(Long clientId);

    @Query("SELECT COALESCE(SUM(f.montantTTC), 0) FROM FactureEntity f WHERE f.statut = :statut")
    BigDecimal sumMontantTTCByStatut(@Param("statut") StatutFacture statut);

    @Query(
        "SELECT COALESCE(SUM(f.montantTTC), 0) FROM FactureEntity f WHERE f.dateFacture BETWEEN :startDate AND :endDate AND f.statut = :statut"
    )
    BigDecimal sumMontantTTCByDateFactureBetweenAndStatut(
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("statut") StatutFacture statut
    );

    List<FactureEntity> findByConventionId(Long conventionId);

    List<FactureEntity> findByConvention_Client_Id(Long clientId);

    @Query("SELECT MAX(f.numFacture) FROM FactureEntity f WHERE f.numFacture BETWEEN :min AND :max")
    Long findMaxNumFactureBetween(@Param("min") long min, @Param("max") long max);

    @Query("SELECT f.ancienneRef FROM FactureEntity f WHERE f.ancienneRef LIKE :prefixe")
    List<String> findReferencesCommencantPar(@Param("prefixe") String prefixe);

    boolean existsByAncienneRefAndIdNot(String ancienneRef, Long id);

    boolean existsByAncienneRef(String ancienneRef);

    Page<FactureEntity> findByConvention_CreatedByUnite_Id(Long uniteId, Pageable pageable);
    Page<FactureEntity> findByConvention_CreatedByUnite_Parent_Id(Long parentId, Pageable pageable);
}
