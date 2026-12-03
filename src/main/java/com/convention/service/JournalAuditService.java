package com.convention.service;

import com.convention.domain.JournalAuditEntity;
import com.convention.repository.JournalAuditRepository;
import com.convention.security.SecurityUtils;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Écrit le journal d'audit dans la même transaction que l'opération : pas d'opération sans trace. */
@Service
@Transactional
public class JournalAuditService {

    private final JournalAuditRepository repository;
    private final DataScopeService dataScopeService;

    public JournalAuditService(JournalAuditRepository repository, DataScopeService dataScopeService) {
        this.repository = repository;
        this.dataScopeService = dataScopeService;
    }

    public void tracer(String objet, Long objetId, String reference, String action, String details) {
        JournalAuditEntity j = new JournalAuditEntity();
        j.setDateAction(Instant.now());
        j.setUtilisateur(SecurityUtils.getCurrentUserLogin().filter(l -> !"anonymousUser".equals(l)).orElse("anonyme"));
        j.setNiveau(dataScopeService.niveauCourant().map(Enum::name).orElse(dataScopeService.estAdmin() ? "ADMIN" : null));
        j.setObjet(objet);
        j.setObjetId(objetId);
        j.setReference(reference != null && reference.length() > 100 ? reference.substring(0, 100) : reference);
        j.setAction(action);
        j.setDetails(details != null && details.length() > 2000 ? details.substring(0, 2000) : details);
        repository.save(j);
    }

    @Transactional(readOnly = true)
    public Page<JournalAuditEntity> rechercher(String objet, String utilisateur, Pageable pageable) {
        return repository.rechercher(blank(objet), blank(utilisateur), pageable);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
