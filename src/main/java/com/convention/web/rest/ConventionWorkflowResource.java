package com.convention.web.rest;

import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.CauseSuspension;
import com.convention.service.ConventionWorkflowService;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/convention-workflow")
public class ConventionWorkflowResource {

    private static final Logger LOG = LoggerFactory.getLogger(ConventionWorkflowResource.class);

    private final ConventionWorkflowService workflowService;
    private final com.convention.service.HistoriqueStatutService historiqueStatutService;

    public ConventionWorkflowResource(
        ConventionWorkflowService workflowService,
        com.convention.service.HistoriqueStatutService historiqueStatutService
    ) {
        this.workflowService = workflowService;
        this.historiqueStatutService = historiqueStatutService;
    }

    // ─── Approbation hiérarchique ─────────────────────────────────────────────

    /** SERVICE: BROUILLON/REJETE → SOUMIS */
    @PutMapping("/{id}/soumettre")
    public ResponseEntity<ConventionEntity> soumettre(@PathVariable Long id) {
        LOG.debug("Soumission convention: {}", id);
        return ResponseEntity.ok(workflowService.soumettre(id));
    }

    /** SERVICE: SOUMIS → BROUILLON (retrait de la soumission) */
    @PutMapping("/{id}/rappeler")
    public ResponseEntity<ConventionEntity> rappeler(@PathVariable Long id) {
        LOG.debug("Rappel convention: {}", id);
        return ResponseEntity.ok(workflowService.rappeler(id));
    }

    /** DEPARTEMENT: SOUMIS → APPROUVE_DEPT */
    @PutMapping("/{id}/approuver-dept")
    public ResponseEntity<ConventionEntity> approuverDept(@PathVariable Long id) {
        LOG.debug("Approbation département: {}", id);
        return ResponseEntity.ok(workflowService.approuverDept(id));
    }

    /** DIRECTION: APPROUVE_DEPT → ACTIVE */
    @PutMapping("/{id}/approuver-direction")
    public ResponseEntity<ConventionEntity> approuverDirection(@PathVariable Long id) {
        LOG.debug("Approbation direction: {}", id);
        return ResponseEntity.ok(workflowService.approuverDirection(id));
    }

    /** DEPARTEMENT: SOUMIS → REJETE (retour au service) ; DIRECTION: APPROUVE_DEPT → SOUMIS (retour au département) */
    @PutMapping("/{id}/rejeter")
    public ResponseEntity<ConventionEntity> rejeter(
        @PathVariable Long id,
        @RequestParam(required = false, defaultValue = "") String commentaire
    ) {
        LOG.debug("Rejet convention: {}", id);
        return ResponseEntity.ok(workflowService.rejeter(id, commentaire));
    }

    // ─── Statut opérationnel ──────────────────────────────────────────────────

    /**
     * Corps de la suspension : cause (CLIENT = mois facturés, AGENCE = mois non facturés) et motif obligatoires ;
     * date d'effet facultative (aujourd'hui par défaut, antérieure permise).
     */
    public record SuspensionRequest(CauseSuspension cause, String motif, LocalDate dateDebut) {}

    /** Historique d'une suspension renvoyé au client. */
    public record SuspensionDTO(
        Long id,
        CauseSuspension cause,
        String motif,
        LocalDate dateDebut,
        LocalDate dateFin,
        String suspenduPar,
        String reactivePar
    ) {}

    @PutMapping("/{id}/suspend")
    public ResponseEntity<ConventionEntity> suspendConvention(
        @PathVariable Long id,
        @RequestBody(required = false) SuspensionRequest request
    ) {
        LOG.debug("Suspension: {}", id);
        CauseSuspension cause = request != null ? request.cause() : null;
        String motif = request != null ? request.motif() : null;
        LocalDate dateDebut = request != null ? request.dateDebut() : null;
        return ResponseEntity.ok(workflowService.suspendConvention(id, cause, motif, dateDebut));
    }

    /** {@code GET /convention-workflow/:id/historique} : changements de statut (qui, quand, de quoi vers quoi). */
    @GetMapping("/{id}/historique")
    public ResponseEntity<List<com.convention.domain.HistoriqueStatutConventionEntity>> historique(@PathVariable Long id) {
        return ResponseEntity.ok(historiqueStatutService.historique(id));
    }

    @GetMapping("/{id}/suspensions")
    public ResponseEntity<List<SuspensionDTO>> suspensions(@PathVariable Long id) {
        return ResponseEntity.ok(
            workflowService
                .suspensions(id)
                .stream()
                .map(s ->
                    new SuspensionDTO(
                        s.getId(),
                        s.getCause(),
                        s.getMotif(),
                        s.getDateDebut(),
                        s.getDateFin(),
                        s.getSuspenduPar(),
                        s.getReactivePar()
                    )
                )
                .toList()
        );
    }

    @PutMapping("/{id}/reactivate")
    public ResponseEntity<ConventionEntity> reactivateConvention(@PathVariable Long id) {
        LOG.debug("Réactivation: {}", id);
        return ResponseEntity.ok(workflowService.reactivateConvention(id));
    }

    @PutMapping("/{id}/terminate")
    public ResponseEntity<ConventionEntity> terminateConvention(@PathVariable Long id) {
        LOG.debug("Clôture: {}", id);
        return ResponseEntity.ok(workflowService.terminateConvention(id));
    }

    @PutMapping("/{id}/annuler")
    public ResponseEntity<ConventionEntity> annuler(
        @PathVariable Long id,
        @RequestParam(required = false, defaultValue = "") String motif
    ) {
        LOG.debug("Annulation: {}", id);
        return ResponseEntity.ok(workflowService.annulerConvention(id, motif));
    }
}
