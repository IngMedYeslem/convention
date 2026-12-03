package com.convention.web.rest;

import com.convention.domain.FactureEntity;
import com.convention.service.FactureGenerationService;
import com.convention.service.FactureMonitoringService;
import com.convention.service.dto.FactureDTO;
import com.convention.service.dto.FacturePrevueDTO;
import com.convention.service.mapper.FactureMapper;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Génération des factures selon les règles de chaque catégorie de convention.
 */
@RestController
@RequestMapping("/api/facture-generation")
public class FactureGenerationResource {

    private static final Logger LOG = LoggerFactory.getLogger(FactureGenerationResource.class);

    /** Corps de requête : période (1er du mois, ou 1er janvier pour l'annuel) et unités éventuelles. */
    public record PeriodeRequest(LocalDate periode, Long unites) {}

    private final FactureGenerationService generationService;
    private final FactureMonitoringService monitoringService;
    private final FactureMapper factureMapper;

    public FactureGenerationResource(
        FactureGenerationService generationService,
        FactureMonitoringService monitoringService,
        FactureMapper factureMapper
    ) {
        this.generationService = generationService;
        this.monitoringService = monitoringService;
        this.factureMapper = factureMapper;
    }

    /** {@code POST /facture-generation/convention/:id/signature} : première moitié du montant initial. */
    @PostMapping("/convention/{id}/signature")
    public ResponseEntity<FactureDTO> genererSignature(@PathVariable Long id) {
        LOG.debug("REST request to generate signature invoice for convention {}", id);
        return ResponseEntity.ok(factureMapper.toDto(generationService.genererFactureSignature(id)));
    }

    /** {@code POST /facture-generation/convention/:id/livraison} : seconde moitié du montant initial. */
    @PostMapping("/convention/{id}/livraison")
    public ResponseEntity<FactureDTO> genererLivraison(@PathVariable Long id) {
        LOG.debug("REST request to generate delivery invoice for convention {}", id);
        return ResponseEntity.ok(factureMapper.toDto(generationService.genererFactureLivraison(id)));
    }

    /** {@code POST /facture-generation/convention/:id/periode} : redevance mensuelle ou annuelle d'une période. */
    @PostMapping("/convention/{id}/periode")
    public ResponseEntity<FactureDTO> genererPeriode(@PathVariable Long id, @RequestBody PeriodeRequest request) {
        LOG.debug("REST request to generate invoice for convention {} period {}", id, request.periode());
        FactureEntity f = generationService.genererPourPeriode(id, request.periode(), request.unites());
        return ResponseEntity.ok(factureMapper.toDto(f));
    }

    /** {@code POST /facture-generation/convention/:id} : facture du mois (ou de l'année) en cours. */
    @PostMapping("/convention/{id}")
    public ResponseEntity<FactureDTO> generateFactureFromConvention(@PathVariable Long id) {
        return ResponseEntity.ok(factureMapper.toDto(generationService.generateFactureFromConvention(id)));
    }

    /**
     * {@code POST /facture-generation/active-conventions} : génère toutes les factures manquantes à montant connu
     * (banques, ministères, acomptes, soldes livrés). Les factures télécom nécessitent la saisie des unités.
     */
    @PostMapping("/active-conventions")
    public ResponseEntity<List<FactureDTO>> generateFacturesForActiveConventions() {
        LOG.debug("REST request to generate missing invoices for active conventions");
        List<FactureDTO> generees = new ArrayList<>();
        for (FacturePrevueDTO p : monitoringService.getDashboardMonitoring()) {
            if (!FactureMonitoringService.MANQUANTE.equals(p.getStatut()) || p.isUnitesRequises()) {
                continue;
            }
            FactureEntity f =
                switch (p.getTypeFacture()) {
                    case "ACOMPTE_SIGNATURE" -> generationService.genererFactureSignature(p.getConventionId());
                    case "SOLDE_LIVRAISON" -> generationService.genererFactureLivraison(p.getConventionId());
                    default -> generationService.genererPourPeriode(p.getConventionId(), p.getDatePrevue(), null);
                };
            generees.add(factureMapper.toDto(f));
        }
        return ResponseEntity.ok(generees);
    }
}
