package com.convention.web.rest;

import com.convention.domain.ParametreAgenceEntity;
import com.convention.repository.ParametreAgenceRepository;
import com.convention.security.SecurityUtils;
import com.convention.service.DataScopeService;
import com.convention.web.rest.errors.BadRequestAlertException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Données officielles de l'Agence (NIF, adresse, téléphone, e-mail, comptes) imprimées sur la facture
 * et la lettre de paiement. Lecture : tout utilisateur connecté. Modification : Direction ou administrateur.
 */
@RestController
@RequestMapping("/api/parametres-agence")
@Transactional
public class ParametreAgenceResource {

    public record ParametreAgenceDTO(
        @Size(max = 50) String nif,
        @Size(max = 255) String adresse,
        @Size(max = 50) String telephone,
        @Size(max = 100) String email,
        @Size(max = 50) String compteTresor,
        @Size(max = 50) String compteOperation,
        Boolean provisoire,
        Instant dateModification,
        String modifiePar
    ) {}

    private final ParametreAgenceRepository repository;
    private final DataScopeService dataScopeService;
    private final com.convention.service.JournalAuditService journal;

    public ParametreAgenceResource(
        ParametreAgenceRepository repository,
        DataScopeService dataScopeService,
        com.convention.service.JournalAuditService journal
    ) {
        this.journal = journal;
        this.repository = repository;
        this.dataScopeService = dataScopeService;
    }

    @GetMapping
    public ResponseEntity<ParametreAgenceDTO> lire() {
        return ResponseEntity.ok(versDto(charger()));
    }

    @PutMapping
    public ResponseEntity<ParametreAgenceDTO> modifier(@Valid @RequestBody ParametreAgenceDTO dto) {
        // paramétrage : la Direction ou l'administrateur (donnée de configuration, pas une opération métier)
        if (!dataScopeService.estDirection() && !dataScopeService.estAdmin()) {
            throw new BadRequestAlertException(
                "Seule la Direction ou l'administrateur peut modifier les données de l'Agence",
                "parametreAgence",
                "parametres.directionseule"
            );
        }
        ParametreAgenceEntity p = charger();
        String avant = resume(p);
        p.setNIF(nettoyer(dto.nif()));
        p.setAdresse(nettoyer(dto.adresse()));
        p.setTelephone(nettoyer(dto.telephone()));
        p.setEmail(nettoyer(dto.email()));
        p.setCompteTresor(nettoyer(dto.compteTresor()));
        p.setCompteOperation(nettoyer(dto.compteOperation()));
        p.setProvisoire(false);
        p.setDateModification(Instant.now());
        p.setModifiePar(SecurityUtils.getCurrentUserLogin().orElse(null));
        ParametreAgenceEntity sauve = repository.save(p);
        // les comptes bancaires imprimés sur les factures sont sensibles : toute modification est journalisée
        journal.tracer(
            "PARAMETRES_AGENCE",
            sauve.getId(),
            "Données de l'Agence",
            "MODIFICATION",
            "Avant : " + avant + " | Après : " + resume(sauve)
        );
        return ResponseEntity.ok(versDto(sauve));
    }

    private static String resume(ParametreAgenceEntity p) {
        return (
            "NIF " +
            p.getNIF() +
            ", tél. " +
            p.getTelephone() +
            ", e-mail " +
            p.getEmail() +
            ", compte Trésor " +
            p.getCompteTresor() +
            ", compte opérations " +
            p.getCompteOperation() +
            ", adresse " +
            p.getAdresse()
        );
    }

    /** La ligne unique ; recréée avec les valeurs provisoires si elle manque. */
    private ParametreAgenceEntity charger() {
        return repository.findById(ParametreAgenceEntity.ID_UNIQUE).orElseGet(() -> repository.save(defauts()));
    }

    private static ParametreAgenceEntity defauts() {
        ParametreAgenceEntity p = new ParametreAgenceEntity();
        p.setId(ParametreAgenceEntity.ID_UNIQUE);
        p.setNIF("000000000");
        p.setAdresse("Nouakchott — Mauritanie");
        p.setTelephone("+222 00 00 00 00");
        p.setEmail("contact@anrpts.mr");
        p.setCompteTresor("430300855");
        p.setCompteOperation("3211001");
        p.setProvisoire(true);
        return p;
    }

    private static String nettoyer(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static ParametreAgenceDTO versDto(ParametreAgenceEntity p) {
        return new ParametreAgenceDTO(
            p.getNIF(),
            p.getAdresse(),
            p.getTelephone(),
            p.getEmail(),
            p.getCompteTresor(),
            p.getCompteOperation(),
            p.getProvisoire(),
            p.getDateModification(),
            p.getModifiePar()
        );
    }
}
