package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.FactureEntity;
import com.convention.domain.FactureGlobaleEntity;
import com.convention.domain.PaymentEntity;
import com.convention.domain.enumeration.ModePaiement;
import com.convention.domain.enumeration.StatutFacture;
import com.convention.domain.enumeration.TypeFacture;
import com.convention.repository.ConventionRepository;
import com.convention.repository.FactureGlobaleRepository;
import com.convention.repository.FactureRepository;
import com.convention.repository.PaymentRepository;
import com.convention.service.dto.FactureDTO;
import com.convention.service.dto.PaymentDTO;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Factures globales (récapitulatives) : regrouper plusieurs factures d'une même convention en un seul document
 * pour le client (ex. 3 mois ou 12 mois), l'annuler, et la régler en une fois.
 * Les factures regroupées ne sont pas modifiées : le contrôle de facturation continue de s'appuyer sur elles.
 */
@Service
@Transactional
public class FactureGlobaleService {

    private static final String ENTITY = "factureGlobale";

    private final FactureGlobaleRepository globaleRepository;
    private final FactureRepository factureRepository;
    private final ConventionRepository conventionRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final DataScopeService dataScopeService;
    private final JournalAuditService journal;

    public FactureGlobaleService(
        FactureGlobaleRepository globaleRepository,
        FactureRepository factureRepository,
        ConventionRepository conventionRepository,
        PaymentRepository paymentRepository,
        PaymentService paymentService,
        DataScopeService dataScopeService,
        JournalAuditService journal
    ) {
        this.globaleRepository = globaleRepository;
        this.factureRepository = factureRepository;
        this.conventionRepository = conventionRepository;
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.dataScopeService = dataScopeService;
        this.journal = journal;
    }

    // ---- DTO ----

    /** Une facture regroupée, telle qu'elle apparaît sur la facture globale. */
    public record Ligne(
        Long factureId,
        String reference,
        LocalDate dateFacture,
        TypeFacture typeFacture,
        String libelle,
        BigDecimal montantHT,
        BigDecimal montantTVA,
        BigDecimal montantTTC,
        BigDecimal montantPaye,
        StatutFacture statut
    ) {}

    public record Vue(
        Long id,
        String reference,
        LocalDate dateFacture,
        StatutFacture statut,
        boolean payee,
        BigDecimal montantHT,
        BigDecimal montantTVA,
        BigDecimal montantTTC,
        BigDecimal montantPaye,
        BigDecimal resteAPayer,
        String observations,
        String motifAnnulation,
        Long clientId,
        String nomClient,
        Long conventionId,
        Long numConvention,
        List<Ligne> factures
    ) {}

    public record Creation(Long conventionId, List<Long> factureIds, LocalDate dateFacture, String observations) {}

    public record Reglement(String numPaiement, LocalDate datePaiement, ModePaiement modePaiement, String reference, String observations) {}

    // ---- lecture ----

    @Transactional(readOnly = true)
    public List<Vue> parConvention(Long conventionId) {
        ConventionEntity conv = convention(conventionId);
        dataScopeService.verifierPerimetre(conv);
        return globaleRepository.findByConventionIdOrderByIdDesc(conventionId).stream().map(this::vue).toList();
    }

    @Transactional(readOnly = true)
    public Vue lire(Long id) {
        FactureGlobaleEntity g = trouver(id);
        dataScopeService.verifierPerimetre(g.getConvention());
        return vue(g);
    }

    // ---- création ----

    public Vue creer(Creation demande) {
        if (demande == null || demande.conventionId() == null) {
            throw erreur("La convention est obligatoire", "conventionabsente");
        }
        ConventionEntity conv = convention(demande.conventionId());
        dataScopeService.verifierPerimetre(conv);
        List<Long> ids = demande.factureIds() == null
            ? List.of()
            : demande.factureIds().stream().filter(Objects::nonNull).distinct().toList();
        if (ids.size() < 2) {
            throw erreur("Sélectionnez au moins deux factures à regrouper", "minimumdeux");
        }
        LocalDate date = demande.dateFacture() != null ? demande.dateFacture() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) {
            throw erreur("La date de la facture globale ne peut pas être dans le futur", "datefuture");
        }

        List<FactureEntity> factures = new ArrayList<>();
        for (Long id : ids) {
            FactureEntity f = factureRepository.findById(id).orElseThrow(() -> erreur("Facture introuvable : " + id, "factureintrouvable"));
            String ref = ref(f);
            if (f.getConvention() == null || !conv.getId().equals(f.getConvention().getId())) {
                throw erreur("La facture " + ref + " n'appartient pas à cette convention", "autreconvention", "ref", ref);
            }
            if (f.getStatut() == StatutFacture.ANNULEE || f.getStatut() == StatutFacture.BROUILLON) {
                throw erreur("La facture " + ref + " n'est pas émise", "nonemise", "ref", ref);
            }
            if (f.getTypeFacture() == TypeFacture.AVOIR) {
                throw erreur("Un avoir ne se regroupe pas", "avoir", "ref", ref);
            }
            List<FactureGlobaleEntity> deja = globaleRepository.findActivesContenant(f.getId(), StatutFacture.ANNULEE);
            if (!deja.isEmpty()) {
                throw erreur(
                    "La facture " + ref + " est déjà dans la facture globale " + deja.get(0).getReference(),
                    "dejaregroupee",
                    "ref",
                    ref,
                    "globale",
                    deja.get(0).getReference()
                );
            }
            factures.add(f);
        }
        factures.sort((a, b) -> {
            int c = Objects.compare(a.getDateFacture(), b.getDateFacture(), java.util.Comparator.nullsLast(LocalDate::compareTo));
            return c != 0 ? c : Long.compare(a.getId(), b.getId());
        });
        LocalDate plusRecente = factures
            .stream()
            .map(FactureEntity::getDateFacture)
            .filter(Objects::nonNull)
            .max(LocalDate::compareTo)
            .orElse(null);
        if (plusRecente != null && date.isBefore(plusRecente)) {
            throw erreur("La facture globale ne peut pas être antérieure à la plus récente facture regroupée", "dateavantfactures");
        }

        FactureGlobaleEntity g = new FactureGlobaleEntity();
        g.setReference(prochaineReference(date.getYear()));
        g.setDateFacture(date);
        g.setStatut(StatutFacture.EMISE);
        g.setClient(conv.getClient());
        g.setConvention(conv);
        g.setObservations(demande.observations() != null && !demande.observations().isBlank() ? demande.observations().trim() : null);
        g.setDateCreation(Instant.now());
        g.setFactures(new LinkedHashSet<>(factures));
        BigDecimal ht = somme(factures.stream().map(FactureEntity::getMontantTotal).toList());
        BigDecimal ttc = somme(factures.stream().map(FactureGlobaleService::ttc).toList());
        g.setMontantHT(ht);
        g.setMontantTTC(ttc);
        g.setMontantTVA(ttc.subtract(ht));
        g = globaleRepository.save(g);
        journal.tracer(
            "FACTURE_GLOBALE",
            g.getId(),
            g.getReference(),
            "CREATION",
            "Conv. N° " +
            conv.getNumConvention() +
            " — " +
            factures.size() +
            " factures (" +
            String.join(", ", factures.stream().map(FactureGlobaleService::ref).toList()) +
            ") — TTC " +
            ttc
        );
        return vue(g);
    }

    // ---- annulation ----

    /** Annule la facture globale ; les factures regroupées redeviennent libres (elles ne sont pas annulées). */
    public Vue annuler(Long id, String motif) {
        FactureGlobaleEntity g = trouver(id);
        dataScopeService.verifierPerimetre(g.getConvention());
        if (g.getStatut() == StatutFacture.ANNULEE) {
            throw erreur("La facture globale est déjà annulée", "dejaannulee");
        }
        if (motif == null || motif.isBlank()) {
            throw erreur("Le motif d'annulation est obligatoire", "motifabsent");
        }
        g.setStatut(StatutFacture.ANNULEE);
        g.setMotifAnnulation(motif.trim());
        g = globaleRepository.save(g);
        journal.tracer("FACTURE_GLOBALE", g.getId(), g.getReference(), "ANNULATION", "Motif : " + g.getMotifAnnulation());
        return vue(g);
    }

    // ---- règlement ----

    /**
     * Règle la facture globale en une fois : un paiement est enregistré sur chaque facture regroupée pour son reste à payer
     * (mêmes contrôles qu'un paiement saisi à la main). Les factures déjà payées sont ignorées.
     */
    public Vue regler(Long id, Reglement r) {
        FactureGlobaleEntity g = trouver(id);
        dataScopeService.verifierPerimetre(g.getConvention());
        if (g.getStatut() == StatutFacture.ANNULEE) {
            throw erreur("Une facture globale annulée ne se règle pas", "annulee");
        }
        if (r == null || r.datePaiement() == null || r.modePaiement() == null || r.numPaiement() == null || r.numPaiement().isBlank()) {
            throw erreur("Numéro, date et mode de paiement sont obligatoires", "reglementincomplet");
        }
        if (r.datePaiement().isBefore(g.getDateFacture())) {
            throw erreur("La date de paiement est antérieure à la facture globale", "dateavantfacture");
        }
        List<FactureEntity> aPayer = g.getFactures().stream().filter(f -> reste(f).signum() > 0).toList();
        if (aPayer.isEmpty()) {
            throw erreur("Toutes les factures regroupées sont déjà payées", "dejapayee");
        }
        int n = 0;
        for (FactureEntity f : aPayer) {
            n++;
            PaymentDTO p = new PaymentDTO();
            p.setNumPaiement(aPayer.size() == 1 ? r.numPaiement().trim() : r.numPaiement().trim() + "-" + n);
            p.setDatePaiement(r.datePaiement());
            p.setModePaiement(r.modePaiement());
            p.setMontant(reste(f));
            p.setReference(r.reference());
            p.setObservations(
                "Règlement de la facture globale " +
                g.getReference() +
                (r.observations() != null && !r.observations().isBlank() ? " — " + r.observations().trim() : "")
            );
            FactureDTO fd = new FactureDTO();
            fd.setId(f.getId());
            p.setFacture(fd);
            paymentService.save(p);
        }
        journal.tracer(
            "FACTURE_GLOBALE",
            g.getId(),
            g.getReference(),
            "REGLEMENT",
            n + " paiement(s) — " + r.numPaiement() + " du " + r.datePaiement()
        );
        return vue(trouver(id));
    }

    /** Vrai si la facture fait partie d'une facture globale non annulée (elle ne peut alors pas être annulée seule). */
    @Transactional(readOnly = true)
    public List<String> globalesActivesContenant(Long factureId) {
        return globaleRepository
            .findActivesContenant(factureId, StatutFacture.ANNULEE)
            .stream()
            .map(FactureGlobaleEntity::getReference)
            .toList();
    }

    // ---- helpers ----

    private Vue vue(FactureGlobaleEntity g) {
        List<Ligne> lignes = new ArrayList<>();
        BigDecimal paye = BigDecimal.ZERO;
        for (FactureEntity f : g.getFactures()) {
            BigDecimal pf = paye(f);
            paye = paye.add(pf);
            lignes.add(
                new Ligne(
                    f.getId(),
                    ref(f),
                    f.getDateFacture(),
                    f.getTypeFacture(),
                    f.getObservations(),
                    nvl(f.getMontantTotal()),
                    ttc(f).subtract(nvl(f.getMontantTotal())),
                    ttc(f),
                    pf,
                    f.getStatut()
                )
            );
        }
        BigDecimal ttc = nvl(g.getMontantTTC());
        BigDecimal reste = ttc.subtract(paye).max(BigDecimal.ZERO);
        ConventionEntity c = g.getConvention();
        return new Vue(
            g.getId(),
            g.getReference(),
            g.getDateFacture(),
            g.getStatut(),
            g.getStatut() != StatutFacture.ANNULEE && reste.signum() == 0,
            g.getMontantHT(),
            g.getMontantTVA(),
            g.getMontantTTC(),
            paye,
            reste,
            g.getObservations(),
            g.getMotifAnnulation(),
            g.getClient() != null ? g.getClient().getId() : null,
            g.getClient() != null ? g.getClient().getNomClient() : null,
            c != null ? c.getId() : null,
            c != null ? c.getNumConvention() : null,
            lignes
        );
    }

    private BigDecimal paye(FactureEntity f) {
        return paymentRepository
            .findByFactureId(f.getId())
            .stream()
            .map(PaymentEntity::getMontant)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal reste(FactureEntity f) {
        return ttc(f).subtract(paye(f)).max(BigDecimal.ZERO);
    }

    private static BigDecimal ttc(FactureEntity f) {
        return f.getMontantTTC() != null ? f.getMontantTTC() : nvl(f.getMontantTotal());
    }

    private static String ref(FactureEntity f) {
        return f.getAncienneRef() != null ? f.getAncienneRef() : String.valueOf(f.getNumFacture());
    }

    private static BigDecimal somme(List<BigDecimal> l) {
        return l.stream().filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    /** Référence AAAA/FG/NNN, séquence annuelle propre aux factures globales. */
    private synchronized String prochaineReference(int annee) {
        String prefixe = annee + "/FG/";
        int max = 0;
        for (String ref : globaleRepository.findReferencesCommencantPar(prefixe + "%")) {
            try {
                max = Math.max(max, Integer.parseInt(ref.substring(prefixe.length()).trim()));
            } catch (NumberFormatException | IndexOutOfBoundsException ignored) {
                // hors format
            }
        }
        return String.format("%s%03d", prefixe, max + 1);
    }

    private ConventionEntity convention(Long id) {
        return conventionRepository.findById(id).orElseThrow(() -> erreur("Convention introuvable : " + id, "conventionintrouvable"));
    }

    private FactureGlobaleEntity trouver(Long id) {
        return globaleRepository.findById(id).orElseThrow(() -> erreur("Facture globale introuvable : " + id, "introuvable"));
    }

    private static BadRequestAlertException erreur(String message, String cle, Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            params.put((String) kv[i], kv[i + 1]);
        }
        return new BadRequestAlertException(message, ENTITY, "globale." + cle, params);
    }
}
