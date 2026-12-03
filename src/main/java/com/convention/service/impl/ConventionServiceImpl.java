package com.convention.service.impl;

import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.NiveauHierarchique;
import com.convention.domain.enumeration.StatutConvention;
import com.convention.repository.ClientRepository;
import com.convention.repository.ConventionRepository;
import com.convention.repository.UniteOrganisationnelleRepository;
import com.convention.repository.UserRepository;
import com.convention.security.SecurityUtils;
import com.convention.service.ConventionService;
import com.convention.service.DataScopeService;
import com.convention.service.HistoriqueStatutService;
import com.convention.service.dto.ConventionDTO;
import com.convention.service.mapper.ConventionMapper;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ConventionServiceImpl implements ConventionService {

    private static final Logger LOG = LoggerFactory.getLogger(ConventionServiceImpl.class);

    private final ConventionRepository conventionRepository;
    private final ClientRepository clientRepository;
    private final ConventionMapper conventionMapper;
    private final UserRepository userRepository;
    private final UniteOrganisationnelleRepository uniteRepository;

    private final DataScopeService dataScopeService;
    private final HistoriqueStatutService historiqueStatutService;

    /**
     * Séparation des tâches : seul un utilisateur de niveau Service crée et modifie les conventions de son unité ;
     * le statut ne change jamais par la saisie, uniquement par les actions du circuit d'approbation.
     */
    private void verifierService(String cle, String message) {
        dataScopeService.verifierNiveau(NiveauHierarchique.SERVICE, cle, message);
    }

    public ConventionServiceImpl(
        ConventionRepository conventionRepository,
        ClientRepository clientRepository,
        ConventionMapper conventionMapper,
        UserRepository userRepository,
        UniteOrganisationnelleRepository uniteRepository,
        DataScopeService dataScopeService,
        HistoriqueStatutService historiqueStatutService
    ) {
        this.dataScopeService = dataScopeService;
        this.historiqueStatutService = historiqueStatutService;
        this.conventionRepository = conventionRepository;
        this.clientRepository = clientRepository;
        this.conventionMapper = conventionMapper;
        this.userRepository = userRepository;
        this.uniteRepository = uniteRepository;
    }

    @Override
    public ConventionDTO save(ConventionDTO conventionDTO) {
        LOG.debug("Request to save Convention : {}", conventionDTO);
        verifierService("workflow.creationservice", "Seul le service crée les conventions");
        ConventionEntity conventionEntity = conventionMapper.toEntity(conventionDTO);
        // toute convention commence en brouillon, quel que soit le statut envoyé
        conventionEntity.setStatut(StatutConvention.BROUILLON);
        conventionEntity.setCommentaireRejet(null);
        if (conventionDTO.getClient() != null && conventionDTO.getClient().getId() != null) {
            conventionEntity.setClient(clientRepository.getReferenceById(conventionDTO.getClient().getId()));
        }
        // Auto-assign createdByUnite from the current user's unit (only on creation)
        if (conventionDTO.getId() == null) {
            SecurityUtils.getCurrentUserLogin()
                .flatMap(userRepository::findOneWithAuthoritiesByLogin)
                .map(u -> u.getUniteOrg())
                .ifPresent(conventionEntity::setCreatedByUnite);
        } else if (conventionDTO.getCreatedByUniteId() != null) {
            uniteRepository.findById(conventionDTO.getCreatedByUniteId()).ifPresent(conventionEntity::setCreatedByUnite);
        }
        conventionEntity = conventionRepository.save(conventionEntity);
        historiqueStatutService.tracer(conventionEntity, null, "CREATION", null);
        return conventionMapper.toDto(conventionEntity);
    }

    /** Le service modifie les conventions de son unité (le statut reste inchangé). */
    private void verifierModifiable(ConventionEntity c) {
        verifierService("workflow.modificationservice", "Seul le service modifie les conventions");
        dataScopeService.verifierPerimetre(c);
    }

    @Override
    public ConventionDTO update(ConventionDTO conventionDTO) {
        LOG.debug("Request to update Convention : {}", conventionDTO);
        // Load existing entity first so that createdByUnite (and other managed refs) are preserved
        return conventionRepository
            .findById(conventionDTO.getId())
            .map(existing -> {
                verifierModifiable(existing);
                StatutConvention statut = existing.getStatut();
                String commentaire = existing.getCommentaireRejet();
                conventionMapper.partialUpdate(existing, conventionDTO);
                existing.setStatut(statut); // le statut ne se modifie pas par la saisie
                existing.setCommentaireRejet(commentaire);
                if (conventionDTO.getClient() != null && conventionDTO.getClient().getId() != null) {
                    existing.setClient(clientRepository.getReferenceById(conventionDTO.getClient().getId()));
                }
                // createdByUnite intentionally NOT overwritten — preserved from DB
                return conventionRepository.save(existing);
            })
            .map(conventionMapper::toDto)
            .orElseThrow(() -> new RuntimeException("Convention introuvable: " + conventionDTO.getId()));
    }

    @Override
    public Optional<ConventionDTO> partialUpdate(ConventionDTO conventionDTO) {
        LOG.debug("Request to partially update Convention : {}", conventionDTO);

        return conventionRepository
            .findById(conventionDTO.getId())
            .map(existingConvention -> {
                verifierModifiable(existingConvention);
                StatutConvention statut = existingConvention.getStatut();
                String commentaire = existingConvention.getCommentaireRejet();
                conventionMapper.partialUpdate(existingConvention, conventionDTO);
                existingConvention.setStatut(statut);
                existingConvention.setCommentaireRejet(commentaire);
                return existingConvention;
            })
            .map(conventionRepository::save)
            .map(conventionMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConventionDTO> findOne(Long id) {
        LOG.debug("Request to get Convention : {}", id);
        return conventionRepository.findById(id).map(conventionMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete Convention : {}", id);
        ConventionEntity c = conventionRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Convention introuvable", "convention", "idnotfound"));
        verifierModifiable(c);
        if (c.getStatut() != StatutConvention.BROUILLON && c.getStatut() != StatutConvention.REJETE) {
            throw new BadRequestAlertException(
                "Seule une convention en brouillon ou rejetée peut être supprimée",
                "convention",
                "workflow.suppression",
                java.util.Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        historiqueStatutService.supprimer(id);
        conventionRepository.deleteById(id);
    }
}
