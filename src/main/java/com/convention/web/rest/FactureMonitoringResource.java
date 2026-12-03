package com.convention.web.rest;

import com.convention.service.FactureMonitoringService;
import com.convention.service.dto.ClientMonitoringDTO;
import com.convention.service.dto.FacturePrevueDTO;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller pour la surveillance des factures prévues vs réelles.
 */
@RestController
@RequestMapping("/api/facture-monitoring")
public class FactureMonitoringResource {

    private static final Logger LOG = LoggerFactory.getLogger(FactureMonitoringResource.class);

    private final FactureMonitoringService monitoringService;

    public FactureMonitoringResource(FactureMonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    /**
     * GET /facture-monitoring/convention/:id — factures prévues vs réelles pour une convention.
     */
    @GetMapping("/convention/{id}")
    public ResponseEntity<List<FacturePrevueDTO>> getFacturesPrevues(@PathVariable Long id) {
        LOG.debug("REST request to get factures prevues for convention: {}", id);
        return ResponseEntity.ok(monitoringService.getFacturesPrevues(id));
    }

    /**
     * GET /facture-monitoring/anomalies/:id — factures manquantes ou avec écart pour une convention.
     */
    @GetMapping("/anomalies/{id}")
    public ResponseEntity<List<FacturePrevueDTO>> getAnomalies(@PathVariable Long id) {
        LOG.debug("REST request to get anomalies for convention: {}", id);
        return ResponseEntity.ok(monitoringService.getAnomalies(id));
    }

    /**
     * GET /facture-monitoring/dashboard — tableau de bord global toutes conventions actives.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<List<FacturePrevueDTO>> getDashboard() {
        LOG.debug("REST request to get monitoring dashboard");
        return ResponseEntity.ok(monitoringService.getDashboardMonitoring());
    }

    /**
     * GET /facture-monitoring/clients — synthèse par client (attendues, émises, manquantes, écarts).
     */
    @GetMapping("/clients")
    public ResponseEntity<List<ClientMonitoringDTO>> getSyntheseClients() {
        return ResponseEntity.ok(monitoringService.getSyntheseClients());
    }

    /**
     * GET /facture-monitoring/client/:id — factures attendues vs émises de toutes les conventions d'un client.
     */
    @GetMapping("/client/{id}")
    public ResponseEntity<List<FacturePrevueDTO>> getFacturesPrevuesClient(@PathVariable Long id) {
        return ResponseEntity.ok(monitoringService.getFacturesPrevuesClient(id));
    }
}
