package com.convention.repository;

import com.convention.domain.FactureGlobaleEntity;
import com.convention.domain.enumeration.StatutFacture;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FactureGlobaleRepository extends JpaRepository<FactureGlobaleEntity, Long> {
    List<FactureGlobaleEntity> findByConventionIdOrderByIdDesc(Long conventionId);

    /** Factures globales non annulées qui contiennent la facture. */
    @Query("select g from FactureGlobaleEntity g join g.factures f where f.id = :factureId and g.statut <> :annulee")
    List<FactureGlobaleEntity> findActivesContenant(@Param("factureId") Long factureId, @Param("annulee") StatutFacture annulee);

    @Query("select g.reference from FactureGlobaleEntity g where g.reference like :prefixe")
    List<String> findReferencesCommencantPar(@Param("prefixe") String prefixe);
}
