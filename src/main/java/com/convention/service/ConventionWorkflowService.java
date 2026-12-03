package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.SuspensionConventionEntity;
import com.convention.domain.enumeration.CauseSuspension;
import com.convention.domain.enumeration.NiveauHierarchique;
import com.convention.domain.enumeration.StatutConvention;
import com.convention.repository.ConventionRepository;
import com.convention.repository.SuspensionConventionRepository;
import com.convention.security.SecurityUtils;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Workflow d'approbation hiérarchique:
 *   SERVICE     : BROUILLON → [soumettre]        → SOUMIS
 *   DEPARTEMENT : SOUMIS    → [approuver]         → APPROUVE_DEPT
 *   DIRECTION   : APPROUVE_DEPT → [approuver]     → ACTIVE
 *   DEPARTEMENT : SOUMIS → [rejeter] → REJETE (retour au service)
 *   DIRECTION   : APPROUVE_DEPT → [rejeter] → SOUMIS (retour au département, avec le commentaire)
 *   DIRECTION   : suspension / réactivation / clôture / annulation (seule la Direction en décide)
 *   SERVICE     : SOUMIS    → [rappeler]           → BROUILLON
 *   SERVICE     : REJETE    → [soumettre]          → SOUMIS  (re-submission)
 */
@Service
@Transactional
public class ConventionWorkflowService {

    private static final Logger LOG = LoggerFactory.getLogger(ConventionWorkflowService.class);

    private final ConventionRepository conventionRepository;
    private final SuspensionConventionRepository suspensionRepository;
    private final DataScopeService dataScopeService;
    private final HistoriqueStatutService historiqueStatutService;

    public ConventionWorkflowService(
        ConventionRepository conventionRepository,
        SuspensionConventionRepository suspensionRepository,
        DataScopeService dataScopeService,
        HistoriqueStatutService historiqueStatutService
    ) {
        this.historiqueStatutService = historiqueStatutService;
        this.conventionRepository = conventionRepository;
        this.suspensionRepository = suspensionRepository;
        this.dataScopeService = dataScopeService;
    }

    // ─── Approbation hiérarchique ─────────────────────────────────────────────

    /** SERVICE soumet la convention (BROUILLON ou REJETE → SOUMIS) */
    public ConventionEntity soumettre(Long id) {
        LOG.debug("Soumission convention: {}", id);
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        dataScopeService.verifierNiveau(NiveauHierarchique.SERVICE, "workflow.niveau", "Seul le service peut soumettre une convention");
        dataScopeService.verifierPerimetre(c);
        if (c.getStatut() != StatutConvention.BROUILLON && c.getStatut() != StatutConvention.REJETE) {
            throw new BadRequestAlertException(
                "La convention doit être en BROUILLON ou REJETE pour être soumise",
                "convention",
                "workflow.soumettre",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.SOUMIS);
        c.setCommentaireRejet(null);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "SOUMISSION", null);
    }

    /** SERVICE rappelle la convention (SOUMIS → BROUILLON) */
    public ConventionEntity rappeler(Long id) {
        LOG.debug("Rappel convention: {}", id);
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        dataScopeService.verifierNiveau(NiveauHierarchique.SERVICE, "workflow.niveau", "Seul le service peut rappeler une convention");
        dataScopeService.verifierPerimetre(c);
        if (c.getStatut() != StatutConvention.SOUMIS) {
            throw new BadRequestAlertException(
                "La convention doit être en SOUMIS pour être rappelée",
                "convention",
                "workflow.rappeler",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.BROUILLON);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "RAPPEL", null);
    }

    /** DEPARTEMENT approuve (SOUMIS → APPROUVE_DEPT) */
    public ConventionEntity approuverDept(Long id) {
        LOG.debug("Approbation département: {}", id);
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        dataScopeService.verifierNiveau(
            NiveauHierarchique.DEPARTEMENT,
            "workflow.niveau",
            "Seul le département peut donner cette approbation"
        );
        dataScopeService.verifierPerimetre(c);
        if (c.getStatut() != StatutConvention.SOUMIS) {
            throw new BadRequestAlertException(
                "La convention doit être en SOUMIS pour approbation département",
                "convention",
                "workflow.approuverdept",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.APPROUVE_DEPT);
        c.setCommentaireRejet(null);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "APPROBATION_DEPARTEMENT", null);
    }

    /** DIRECTION approuve en final (APPROUVE_DEPT → ACTIVE) */
    public ConventionEntity approuverDirection(Long id) {
        LOG.debug("Approbation direction: {}", id);
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        dataScopeService.verifierNiveau(NiveauHierarchique.DIRECTION, "workflow.niveau", "Seule la Direction peut activer une convention");
        if (c.getStatut() != StatutConvention.APPROUVE_DEPT) {
            throw new BadRequestAlertException(
                "La convention doit être en APPROUVE_DEPT pour approbation direction",
                "convention",
                "workflow.approuverdir",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.ACTIVE);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "APPROBATION_DIRECTION", null);
    }

    /**
     * Rejet : par le département (SOUMIS) la convention revient au service (REJETE) ;
     * par la Direction (APPROUVE_DEPT) elle revient au département (SOUMIS), avec le commentaire.
     */
    public ConventionEntity rejeter(Long id, String commentaire) {
        LOG.debug("Rejet convention: {}", id);
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        if (c.getStatut() == StatutConvention.APPROUVE_DEPT) {
            dataScopeService.verifierNiveau(NiveauHierarchique.DIRECTION, "workflow.niveau", "Seule la Direction peut rejeter à ce stade");
        } else {
            dataScopeService.verifierNiveau(
                NiveauHierarchique.DEPARTEMENT,
                "workflow.niveau",
                "Seul le département peut rejeter à ce stade"
            );
            dataScopeService.verifierPerimetre(c);
        }
        if (c.getStatut() != StatutConvention.SOUMIS && c.getStatut() != StatutConvention.APPROUVE_DEPT) {
            throw new BadRequestAlertException(
                "La convention doit être en attente d'approbation pour être rejetée",
                "convention",
                "workflow.rejeter",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(c.getStatut() == StatutConvention.APPROUVE_DEPT ? StatutConvention.SOUMIS : StatutConvention.REJETE);
        c.setCommentaireRejet(commentaire);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "REJET", commentaire);
    }

    // ─── Gestion du statut opérationnel ──────────────────────────────────────

    /**
     * Suspend une convention active (Direction uniquement). La cause est obligatoire car elle décide de la facturation des mois suspendus :
     * CLIENT → les mois restent dus ; AGENCE → les mois ne sont pas facturés (règle du 15).
     *
     * @param dateDebut date d'effet ; {@code null} = aujourd'hui. Une date antérieure est permise (décision de la Direction),
     *                  mais pas avant le début de la convention ni avant la fin de la suspension précédente.
     */
    public ConventionEntity suspendConvention(Long id, CauseSuspension cause, String motif, LocalDate dateDebut) {
        LOG.debug("Suspension convention: {} ({})", id, cause);
        verifierDirection("suspendre ou réactiver", "suspension.directionseule");
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        if (c.getStatut() != StatutConvention.ACTIVE) {
            throw new BadRequestAlertException(
                "La convention doit être ACTIVE pour être suspendue",
                "convention",
                "workflow.suspendre",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        if (cause == null) {
            throw new BadRequestAlertException("La cause de la suspension est obligatoire", "convention", "suspension.causeabsente");
        }
        if (motif == null || motif.isBlank()) {
            throw new BadRequestAlertException("Le motif de la suspension est obligatoire", "convention", "suspension.motifabsent");
        }
        LocalDate aujourdhui = LocalDate.now();
        LocalDate debut = dateDebut != null ? dateDebut : aujourdhui;
        if (debut.isAfter(aujourdhui)) {
            throw new BadRequestAlertException("La date de suspension ne peut pas être future", "convention", "suspension.datefuture");
        }
        LocalDate debutConvention = c.getDateDebutConv() != null ? c.getDateDebutConv() : c.getDateSignConv();
        if (debutConvention != null && debut.isBefore(debutConvention)) {
            throw new BadRequestAlertException(
                "La date de suspension est antérieure au début de la convention",
                "convention",
                "suspension.dateavantdebut",
                Map.of("date", debutConvention.toString())
            );
        }
        LocalDate finPrecedente = suspensionRepository
            .findByConventionIdOrderByDateDebutAsc(id)
            .stream()
            .map(SuspensionConventionEntity::getDateFin)
            .filter(java.util.Objects::nonNull)
            .max(LocalDate::compareTo)
            .orElse(null);
        if (finPrecedente != null && debut.isBefore(finPrecedente)) {
            throw new BadRequestAlertException(
                "La date de suspension chevauche la suspension précédente",
                "convention",
                "suspension.chevauchement",
                Map.of("date", finPrecedente.toString())
            );
        }
        SuspensionConventionEntity s = new SuspensionConventionEntity();
        s.setConvention(c);
        s.setCause(cause);
        s.setMotif(motif.trim().length() > 500 ? motif.trim().substring(0, 500) : motif.trim());
        s.setDateDebut(debut);
        s.setSuspenduPar(SecurityUtils.getCurrentUserLogin().orElse(null));
        s.setDateCreation(Instant.now());
        suspensionRepository.save(s);

        c.setStatut(StatutConvention.SUSPENDUE);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "SUSPENSION", cause + " — " + motif);
    }

    @Transactional(readOnly = true)
    public List<SuspensionConventionEntity> suspensions(Long conventionId) {
        return suspensionRepository.findByConventionIdOrderByDateDebutAsc(conventionId);
    }

    public ConventionEntity reactivateConvention(Long id) {
        LOG.debug("Réactivation convention: {}", id);
        verifierDirection("suspendre ou réactiver", "suspension.directionseule");
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        if (c.getStatut() != StatutConvention.SUSPENDUE) {
            throw new BadRequestAlertException(
                "La convention doit être SUSPENDUE pour être réactivée",
                "convention",
                "workflow.reactiver",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        suspensionRepository
            .findFirstByConventionIdAndDateFinIsNullOrderByDateDebutDesc(id)
            .ifPresent(susp -> {
                susp.setDateFin(LocalDate.now());
                susp.setReactivePar(SecurityUtils.getCurrentUserLogin().orElse(null));
                suspensionRepository.save(susp);
            });
        c.setStatut(StatutConvention.ACTIVE);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "REACTIVATION", null);
    }

    public ConventionEntity terminateConvention(Long id) {
        LOG.debug("Clôture convention: {}", id);
        verifierDirection("clôturer ou annuler", "workflow.directionseule");
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        if (c.getStatut() == StatutConvention.TERMINEE || c.getStatut() == StatutConvention.ANNULEE) {
            throw new BadRequestAlertException(
                "Convention déjà clôturée ou annulée",
                "convention",
                "workflow.cloturee",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.TERMINEE);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "CLOTURE", null);
    }

    public ConventionEntity annulerConvention(Long id, String motif) {
        LOG.debug("Annulation convention: {}", id);
        verifierDirection("clôturer ou annuler", "workflow.directionseule");
        ConventionEntity c = findOrThrow(id);
        StatutConvention ancien = c.getStatut();
        if (c.getStatut() == StatutConvention.TERMINEE || c.getStatut() == StatutConvention.ANNULEE) {
            throw new BadRequestAlertException(
                "Convention déjà clôturée ou annulée",
                "convention",
                "workflow.cloturee",
                Map.of("statut", String.valueOf(c.getStatut()))
            );
        }
        c.setStatut(StatutConvention.ANNULEE);
        c.setCommentaireRejet(motif);
        c.setDateModification(Instant.now());
        return enregistrer(c, ancien, "ANNULATION", motif);
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    /** Enregistre la convention et trace le changement de statut. */
    private ConventionEntity enregistrer(ConventionEntity c, StatutConvention ancien, String action, String commentaire) {
        ConventionEntity sauvee = conventionRepository.save(c);
        historiqueStatutService.tracer(sauvee, ancien, action, commentaire);
        return sauvee;
    }

    /** Suspension, réactivation, clôture et annulation sont décidées par la Direction seule. */
    private void verifierDirection(String action, String cle) {
        if (!dataScopeService.estDirection()) {
            throw new BadRequestAlertException("Seule la Direction peut " + action + " une convention", "convention", cle);
        }
    }

    private ConventionEntity findOrThrow(Long id) {
        return conventionRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Convention introuvable: " + id, "convention", "idnotfound"));
    }
}
