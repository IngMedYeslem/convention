package com.convention.repository;

import com.convention.domain.JournalAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JournalAuditRepository extends JpaRepository<JournalAuditEntity, Long> {
    @Query(
        "select j from JournalAuditEntity j where (:objet is null or j.objet = :objet) " +
        "and (:utilisateur is null or j.utilisateur = :utilisateur) order by j.dateAction desc, j.id desc"
    )
    Page<JournalAuditEntity> rechercher(@Param("objet") String objet, @Param("utilisateur") String utilisateur, Pageable pageable);
}
