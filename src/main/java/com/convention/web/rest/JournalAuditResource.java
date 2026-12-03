package com.convention.web.rest;

import com.convention.domain.JournalAuditEntity;
import com.convention.service.DataScopeService;
import com.convention.service.JournalAuditService;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

/** Consultation du journal d'audit : lecture seule, Direction et administrateur (contrôle). */
@RestController
@RequestMapping("/api/journal-audit")
public class JournalAuditResource {

    private final JournalAuditService service;
    private final DataScopeService dataScopeService;

    public JournalAuditResource(JournalAuditService service, DataScopeService dataScopeService) {
        this.service = service;
        this.dataScopeService = dataScopeService;
    }

    @GetMapping
    public ResponseEntity<List<JournalAuditEntity>> lister(
        @RequestParam(required = false) String objet,
        @RequestParam(required = false) String utilisateur,
        Pageable pageable
    ) {
        if (!dataScopeService.estDirection() && !dataScopeService.estAdmin()) {
            throw new BadRequestAlertException("Journal réservé à la Direction et à l'administrateur", "journal", "journal.acces");
        }
        Page<JournalAuditEntity> page = service.rechercher(objet, utilisateur, pageable);
        return ResponseEntity.ok()
            .headers(PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page))
            .body(page.getContent());
    }
}
