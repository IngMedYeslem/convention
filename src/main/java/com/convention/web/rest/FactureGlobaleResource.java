package com.convention.web.rest;

import com.convention.service.FactureGlobaleService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Factures globales (récapitulatives) d'une convention. */
@RestController
@RequestMapping("/api/factures-globales")
public class FactureGlobaleResource {

    private final FactureGlobaleService service;

    public FactureGlobaleResource(FactureGlobaleService service) {
        this.service = service;
    }

    /** {@code GET /api/factures-globales?conventionId=} : factures globales d'une convention (les plus récentes d'abord). */
    @GetMapping("")
    public List<FactureGlobaleService.Vue> parConvention(@RequestParam Long conventionId) {
        return service.parConvention(conventionId);
    }

    @GetMapping("/{id}")
    public FactureGlobaleService.Vue lire(@PathVariable Long id) {
        return service.lire(id);
    }

    /** {@code POST /api/factures-globales} : regroupe au moins deux factures émises de la convention. */
    @PostMapping("")
    public ResponseEntity<FactureGlobaleService.Vue> creer(@RequestBody FactureGlobaleService.Creation demande) {
        return ResponseEntity.ok(service.creer(demande));
    }

    public record Annulation(String motif) {}

    @PostMapping("/{id}/annuler")
    public FactureGlobaleService.Vue annuler(@PathVariable Long id, @RequestBody Annulation a) {
        return service.annuler(id, a != null ? a.motif() : null);
    }

    /** {@code POST /api/factures-globales/:id/regler} : enregistre un paiement sur chaque facture regroupée restant due. */
    @PostMapping("/{id}/regler")
    public FactureGlobaleService.Vue regler(@PathVariable Long id, @RequestBody FactureGlobaleService.Reglement r) {
        return service.regler(id, r);
    }
}
