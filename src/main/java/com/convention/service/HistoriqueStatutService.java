package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.HistoriqueStatutConventionEntity;
import com.convention.domain.enumeration.StatutConvention;
import com.convention.repository.HistoriqueStatutConventionRepository;
import com.convention.security.SecurityUtils;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Écrit et lit l'historique des statuts des conventions. */
@Service
@Transactional
public class HistoriqueStatutService {

    private final HistoriqueStatutConventionRepository repository;
    private final DataScopeService dataScopeService;

    public HistoriqueStatutService(HistoriqueStatutConventionRepository repository, DataScopeService dataScopeService) {
        this.repository = repository;
        this.dataScopeService = dataScopeService;
    }

    public void tracer(ConventionEntity c, StatutConvention ancien, String action, String commentaire) {
        HistoriqueStatutConventionEntity h = new HistoriqueStatutConventionEntity();
        h.setConventionId(c.getId());
        h.setAction(action);
        h.setAncienStatut(ancien);
        h.setNouveauStatut(c.getStatut());
        h.setUtilisateur(SecurityUtils.getCurrentUserLogin().orElse("système"));
        h.setNiveau(dataScopeService.niveauCourant().map(Enum::name).orElse(dataScopeService.estAdmin() ? "ADMIN" : null));
        h.setDateAction(Instant.now());
        h.setCommentaire(commentaire != null && commentaire.length() > 1000 ? commentaire.substring(0, 1000) : commentaire);
        repository.save(h);
    }

    @Transactional(readOnly = true)
    public List<HistoriqueStatutConventionEntity> historique(Long conventionId) {
        return repository.findByConventionIdOrderByDateActionAscIdAsc(conventionId);
    }

    public void supprimer(Long conventionId) {
        repository.deleteByConventionId(conventionId);
    }
}
