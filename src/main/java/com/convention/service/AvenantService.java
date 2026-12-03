package com.convention.service;

import com.convention.domain.AvenantEntity;
import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.NiveauHierarchique;
import com.convention.domain.enumeration.StatutAvenant;
import com.convention.repository.AvenantRepository;
import com.convention.repository.ConventionRepository;
import com.convention.service.dto.AvenantDTO;
import com.convention.service.mapper.AvenantMapper;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AvenantService {

    private static final Logger LOG = LoggerFactory.getLogger(AvenantService.class);

    private final AvenantRepository avenantRepository;
    private final ConventionRepository conventionRepository;
    private final AvenantMapper avenantMapper;

    private final DataScopeService dataScopeService;
    private final JournalAuditService journal;

    public AvenantService(
        AvenantRepository avenantRepository,
        ConventionRepository conventionRepository,
        AvenantMapper avenantMapper,
        DataScopeService dataScopeService,
        JournalAuditService journal
    ) {
        this.dataScopeService = dataScopeService;
        this.journal = journal;
        this.avenantRepository = avenantRepository;
        this.conventionRepository = conventionRepository;
        this.avenantMapper = avenantMapper;
    }

    public AvenantDTO save(AvenantDTO dto) {
        LOG.debug("Saving avenant: {}", dto);
        // préparé par le service de l'unité qui gère la convention ; signé par la Direction
        dataScopeService.verifierNiveau(NiveauHierarchique.SERVICE, "avenant.serviceseul", "Seul le service prépare les avenants");
        ConventionEntity conv = conventionRepository
            .findById(dto.getConvention() != null ? dto.getConvention().getId() : -1L)
            .orElseThrow(() -> new BadRequestAlertException("Convention introuvable", "avenant", "idnotfound"));
        dataScopeService.verifierPerimetre(conv);
        if (dto.getStatut() == StatutAvenant.SIGNE) {
            throw new BadRequestAlertException(
                "Un avenant est signé par la Direction, pas à la saisie",
                "avenant",
                "avenant.signaturedirection"
            );
        }
        if (dto.getId() != null) {
            avenantRepository
                .findById(dto.getId())
                .filter(existant -> existant.getStatut() == StatutAvenant.SIGNE)
                .ifPresent(existant -> {
                    throw new com.convention.web.rest.errors.BadRequestAlertException(
                        "Un avenant signé ne peut plus être modifié",
                        "avenant",
                        "avenantsigne"
                    );
                });
        }
        AvenantEntity entity = avenantMapper.toEntity(dto);
        if (entity.getDateCreation() == null) {
            entity.setDateCreation(Instant.now());
        }
        if (entity.getNumeroAvenant() == null) {
            Long conventionId = dto.getConvention().getId();
            Integer maxNum = avenantRepository.findMaxNumeroByConventionId(conventionId).orElse(0);
            entity.setNumeroAvenant(maxNum + 1);
        }
        boolean creation = entity.getId() == null;
        entity = avenantRepository.save(entity);
        journal.tracer(
            "AVENANT",
            entity.getId(),
            "Conv. N° " + conv.getNumConvention() + " — avenant " + entity.getNumeroAvenant(),
            creation ? "CREATION" : "MODIFICATION",
            resume(entity)
        );
        return avenantMapper.toDto(entity);
    }

    @Transactional(readOnly = true)
    public List<AvenantDTO> findByConvention(Long conventionId) {
        return avenantRepository.findByConventionIdOrderByNumeroAvenantAsc(conventionId).stream().map(avenantMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public Optional<AvenantDTO> findOne(Long id) {
        return avenantRepository.findById(id).map(avenantMapper::toDto);
    }

    public AvenantDTO signer(Long id) {
        dataScopeService.verifierNiveau(
            NiveauHierarchique.DIRECTION,
            "avenant.signaturedirection",
            "Seule la Direction signe les avenants"
        );
        AvenantEntity avenant = avenantRepository
            .findById(id)
            .orElseThrow(() ->
                new com.convention.web.rest.errors.BadRequestAlertException("Avenant introuvable: " + id, "avenant", "idnotfound")
            );
        if (avenant.getDateSignature() == null) {
            // Les nouveaux tarifs s'appliquent à partir de la date de signature : elle est obligatoire.
            throw new com.convention.web.rest.errors.BadRequestAlertException(
                "Renseignez la date de signature de l'avenant",
                "avenant",
                "datesignatureabsente"
            );
        }
        if (avenant.getDateSignature().isAfter(java.time.LocalDate.now())) {
            throw new BadRequestAlertException("La date de signature ne peut pas être future", "avenant", "avenant.datefuture");
        }
        if (avenant.getStatut() == StatutAvenant.SIGNE) {
            throw new BadRequestAlertException("Avenant déjà signé", "avenant", "avenantsigne");
        }
        avenant.setStatut(StatutAvenant.SIGNE);
        journal.tracer(
            "AVENANT",
            avenant.getId(),
            "Conv. N° " +
            (avenant.getConvention() != null ? avenant.getConvention().getNumConvention() : "?") +
            " — avenant " +
            avenant.getNumeroAvenant(),
            "SIGNATURE",
            resume(avenant)
        );

        // Sauvegarde convention si nécessaire
        if (avenant.getConvention() != null) {
            conventionRepository.save(avenant.getConvention());
        }

        return avenantMapper.toDto(avenantRepository.save(avenant));
    }

    public void delete(Long id) {
        AvenantEntity a = avenantRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Avenant introuvable: " + id, "avenant", "idnotfound"));
        dataScopeService.verifierNiveau(NiveauHierarchique.SERVICE, "avenant.serviceseul", "Seul le service prépare les avenants");
        if (a.getConvention() != null) {
            dataScopeService.verifierPerimetre(a.getConvention());
        }
        if (a.getStatut() == StatutAvenant.SIGNE) {
            throw new BadRequestAlertException("Un avenant signé ne peut plus être supprimé", "avenant", "avenantsigne");
        }
        journal.tracer("AVENANT", id, "avenant " + a.getNumeroAvenant(), "SUPPRESSION", resume(a));
        avenantRepository.deleteById(id);
    }

    private static String resume(AvenantEntity a) {
        return a.getTypeAvenant() + " — " + a.getObjet() + " — signé le " + a.getDateSignature();
    }
}
