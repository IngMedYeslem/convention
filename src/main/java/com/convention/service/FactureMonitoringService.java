package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.DetailFactureEntity;
import com.convention.domain.FactureEntity;
import com.convention.domain.enumeration.CategorieConvention;
import com.convention.domain.enumeration.MotifFactureManuelle;
import com.convention.domain.enumeration.StatutAvenant;
import com.convention.domain.enumeration.StatutConvention;
import com.convention.domain.enumeration.StatutFacture;
import com.convention.domain.enumeration.TypeFacture;
import com.convention.repository.AvenantRepository;
import com.convention.repository.ConventionRepository;
import com.convention.repository.DetailFactureRepository;
import com.convention.repository.FactureRepository;
import com.convention.repository.SuspensionConventionRepository;
import com.convention.service.dto.ClientMonitoringDTO;
import com.convention.service.dto.FacturePrevueDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Surveillance de la facturation : pour chaque convention active, calcule les factures
 * qui devraient exister (règles de {@link TarificationConvention}) et les rapproche
 * des factures réellement émises. Le montant facturé doit être exactement le montant attendu.
 */
@Service
@Transactional(readOnly = true)
public class FactureMonitoringService {

    public static final String OK = "OK";
    public static final String MANQUANTE = "MANQUANTE";
    public static final String ECART = "ECART";
    public static final String A_VENIR = "A_VENIR";
    public static final String NON_PREVUE = "NON_PREVUE";
    /** Période exclue par une suspension imputable à l'Agence : aucune facture attendue. */
    public static final String EXCLUE = "EXCLUE";

    private static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ConventionRepository conventionRepository;
    private final FactureRepository factureRepository;
    private final DetailFactureRepository detailFactureRepository;
    private final SuspensionConventionRepository suspensionRepository;
    private final AvenantRepository avenantRepository;

    public FactureMonitoringService(
        ConventionRepository conventionRepository,
        FactureRepository factureRepository,
        DetailFactureRepository detailFactureRepository,
        SuspensionConventionRepository suspensionRepository,
        AvenantRepository avenantRepository
    ) {
        this.conventionRepository = conventionRepository;
        this.factureRepository = factureRepository;
        this.detailFactureRepository = detailFactureRepository;
        this.suspensionRepository = suspensionRepository;
        this.avenantRepository = avenantRepository;
    }

    /** Révisions de tarifs des avenants signés d'une convention. */
    public List<TarificationConvention.RevisionTarif> revisionsTarif(Long conventionId) {
        return avenantRepository
            .findByConventionIdAndStatutOrderByDateSignatureAsc(conventionId, StatutAvenant.SIGNE)
            .stream()
            .map(TarificationConvention.RevisionTarif::de)
            .toList();
    }

    /** Périodes de suspension d'une convention, pour la règle d'exclusion. */
    public List<TarificationConvention.PeriodeSuspension> periodesSuspension(Long conventionId) {
        return suspensionRepository
            .findByConventionIdOrderByDateDebutAsc(conventionId)
            .stream()
            .map(x -> new TarificationConvention.PeriodeSuspension(x.getDateDebut(), x.getDateFin(), x.getCause()))
            .toList();
    }

    /** Factures attendues d'une convention, à la date du jour. */
    public List<FacturePrevueDTO> getFacturesPrevues(Long conventionId) {
        ConventionEntity conv = conventionRepository
            .findById(conventionId)
            .orElseThrow(() ->
                new com.convention.web.rest.errors.BadRequestAlertException(
                    "Convention introuvable : " + conventionId,
                    "convention",
                    "idnotfound"
                )
            );
        return analyser(conv, LocalDate.now());
    }

    /** Toutes les factures attendues des conventions actives. */
    public List<FacturePrevueDTO> getDashboardMonitoring() {
        List<FacturePrevueDTO> resultat = new ArrayList<>();
        for (ConventionEntity conv : conventionsActives()) {
            resultat.addAll(analyser(conv, LocalDate.now()));
        }
        return resultat;
    }

    /** Factures attendues de toutes les conventions actives d'un client. */
    public List<FacturePrevueDTO> getFacturesPrevuesClient(Long clientId) {
        List<FacturePrevueDTO> resultat = new ArrayList<>();
        for (ConventionEntity conv : conventionsActives()) {
            if (conv.getClient() != null && Objects.equals(conv.getClient().getId(), clientId)) {
                resultat.addAll(analyser(conv, LocalDate.now()));
            }
        }
        return resultat;
    }

    /** Synthèse par client : nombre de factures attendues, émises, manquantes, en écart, et montants. */
    public List<ClientMonitoringDTO> getSyntheseClients() {
        Map<Long, ClientMonitoringDTO> parClient = new LinkedHashMap<>();
        for (ConventionEntity conv : conventionsActives()) {
            if (conv.getClient() == null) {
                continue;
            }
            ClientMonitoringDTO c = parClient.computeIfAbsent(conv.getClient().getId(), id -> {
                ClientMonitoringDTO n = new ClientMonitoringDTO();
                n.setClientId(id);
                n.setNomClient(conv.getClient().getNomClient());
                n.setCategorie(conv.getCategorieConvention() != null ? conv.getCategorieConvention().name() : null);
                n.setMontantPrevu(BigDecimal.ZERO);
                n.setMontantFacture(BigDecimal.ZERO);
                return n;
            });
            c.setNombreConventions(c.getNombreConventions() + 1);
            for (FacturePrevueDTO p : analyser(conv, LocalDate.now())) {
                if (A_VENIR.equals(p.getStatut()) || EXCLUE.equals(p.getStatut())) {
                    continue;
                }
                if (!NON_PREVUE.equals(p.getStatut())) {
                    c.setNombrePrevues(c.getNombrePrevues() + 1);
                }
                if (p.isFactureCreee()) {
                    c.setNombreCreees(c.getNombreCreees() + 1);
                }
                if (MANQUANTE.equals(p.getStatut())) {
                    c.setNombreManquantes(c.getNombreManquantes() + 1);
                }
                if (ECART.equals(p.getStatut()) || NON_PREVUE.equals(p.getStatut())) {
                    c.setNombreEcarts(c.getNombreEcarts() + 1);
                }
                if (p.getMontantPrevu() != null) {
                    c.setMontantPrevu(c.getMontantPrevu().add(p.getMontantPrevu()));
                }
                if (p.getMontantReel() != null) {
                    c.setMontantFacture(c.getMontantFacture().add(p.getMontantReel()));
                }
            }
        }
        parClient.values().forEach(c -> c.setEcart(c.getMontantFacture().subtract(c.getMontantPrevu())));
        return parClient
            .values()
            .stream()
            .sorted(Comparator.comparing(ClientMonitoringDTO::getNomClient, Comparator.nullsLast(String::compareTo)))
            .toList();
    }

    /** Uniquement les lignes à corriger : manquantes, en écart, ou non prévues. */
    public List<FacturePrevueDTO> getAnomalies(Long conventionId) {
        return getFacturesPrevues(conventionId)
            .stream()
            .filter(p -> MANQUANTE.equals(p.getStatut()) || ECART.equals(p.getStatut()) || NON_PREVUE.equals(p.getStatut()))
            .toList();
    }

    // ---- analyse d'une convention ----

    List<FacturePrevueDTO> analyser(ConventionEntity conv, LocalDate aujourdhui) {
        List<FactureEntity> reelles = factureRepository
            .findByConventionId(conv.getId())
            .stream()
            .filter(f -> f.getStatut() != StatutFacture.ANNULEE && f.getTypeFacture() != TypeFacture.AVOIR)
            // prestation ponctuelle hors redevance : ne correspond à aucune échéance
            .filter(f -> f.getMotifManuel() != MotifFactureManuelle.PRESTATION_HORS_TARIF)
            .toList();
        Set<Long> rapprochees = new HashSet<>();
        List<FacturePrevueDTO> prevues = new ArrayList<>();
        List<TarificationConvention.PeriodeSuspension> suspensions = periodesSuspension(conv.getId());
        List<TarificationConvention.RevisionTarif> revisions = revisionsTarif(conv.getId());

        // 1. Montant initial : première moitié à la signature
        BigDecimal sig = TarificationConvention.totalSignature(conv);
        if (sig != null) {
            String pct = TarificationConvention.pourcentageDuMontantInitial(conv, TarificationConvention.montantSignature(conv));
            FacturePrevueDTO p = base(
                conv,
                "ACOMPTE_SIGNATURE",
                conv.getDateSignConv(),
                "Acompte à la signature" +
                (pct != null ? " (" + pct + ")" : "") +
                avecSupplement(conv.getLibelleSupplementSignature(), TarificationConvention.supplementSignature(conv))
            );
            p.setMontantPrevu(sig);
            rapprocher(p, reelles, f -> f.getTypeFacture() == TypeFacture.ACOMPTE, rapprochees);
            prevues.add(p);
        }

        // 2. Montant initial : seconde moitié à la livraison du service
        BigDecimal liv = TarificationConvention.totalLivraison(conv);
        if (liv != null) {
            String pct = TarificationConvention.pourcentageDuMontantInitial(conv, TarificationConvention.montantLivraison(conv));
            FacturePrevueDTO p = base(
                conv,
                "SOLDE_LIVRAISON",
                conv.getDateLivraisonService(),
                "Solde à la livraison du service" +
                (pct != null ? " (" + pct + ")" : "") +
                avecSupplement(conv.getLibelleSupplementLivraison(), TarificationConvention.supplementLivraison(conv))
            );
            p.setMontantPrevu(liv);
            rapprocher(p, reelles, f -> f.getTypeFacture() == TypeFacture.SOLDE, rapprochees);
            if (!p.isFactureCreee() && conv.getDateLivraisonService() == null) {
                p.setStatut(A_VENIR);
            }
            prevues.add(p);
        }

        // 3. Redevances récurrentes selon la catégorie
        CategorieConvention cat = conv.getCategorieConvention();
        if (cat == CategorieConvention.MENSUEL_CONSOMMATION || cat == CategorieConvention.MONTANT_FIXE_MENSUEL) {
            for (LocalDate mois : TarificationConvention.moisFacturables(TarificationConvention.dateReference(conv), aujourdhui)) {
                boolean telecom = cat == CategorieConvention.MENSUEL_CONSOMMATION;
                FacturePrevueDTO p = base(
                    conv,
                    telecom ? "MENSUEL_TELECOM" : "MENSUEL_BANQUE",
                    mois,
                    (telecom ? "Redevance télécom " : "Redevance mensuelle banque ") + mois.format(MOIS)
                );
                if (TarificationConvention.moisExclu(mois, suspensions)) {
                    exclure(p);
                    prevues.add(p);
                    continue;
                }
                if (!telecom) {
                    p.setMontantPrevu(
                        TarificationConvention.montantMensuelBanque(TarificationConvention.tarifEnVigueur(conv, revisions, mois))
                    );
                }
                List<FactureEntity> trouvees = rapprocher(
                    p,
                    reelles,
                    f -> f.getTypeFacture() == TypeFacture.NORMALE && TarificationConvention.memeMois(f.getDateFacture(), mois),
                    rapprochees
                );
                if (telecom) {
                    // Le montant attendu dépend des unités déclarées : on recalcule avec le barème.
                    p.setUnitesRequises(true);
                    if (!trouvees.isEmpty()) {
                        long unites = unitesFacturees(trouvees);
                        p.setUnites(unites);
                        p.setMontantPrevu(
                            TarificationConvention.montantTelecom(
                                TarificationConvention.tarifEnVigueur(conv, revisions, mois),
                                unites
                            ).montantHT()
                        );
                        calculerEcart(p);
                    }
                }
                prevues.add(p);
            }
        } else if (cat == CategorieConvention.ANNUEL && TarificationConvention.parAnneeContractuelle(conv)) {
            analyserAnneesContractuelles(conv, aujourdhui, reelles, rapprochees, prevues, suspensions, revisions);
        } else if (cat == CategorieConvention.ANNUEL) {
            boolean parUnites = TarificationConvention.ministereParUnites(conv);
            LocalDate ref = TarificationConvention.dateReference(conv);
            for (int annee : TarificationConvention.anneesFacturables(ref, aujourdhui)) {
                FacturePrevueDTO p = base(
                    conv,
                    parUnites ? "ANNUEL_MINISTERE_UNITES" : "ANNUEL_MINISTERE_FIXE",
                    LocalDate.of(annee, 1, 1),
                    "Redevance annuelle ministère " + annee
                );
                if (TarificationConvention.anneeExclue(annee, ref, suspensions)) {
                    exclure(p);
                    prevues.add(p);
                    continue;
                }
                if (!parUnites) {
                    p.setMontantPrevu(TarificationConvention.montantAnnuelMinistere(conv, annee, null, suspensions, revisions).montantHT());
                }
                List<FactureEntity> trouvees = rapprocher(
                    p,
                    reelles,
                    f -> f.getTypeFacture() == TypeFacture.NORMALE && f.getDateFacture() != null && f.getDateFacture().getYear() == annee,
                    rapprochees
                );
                if (parUnites) {
                    // Unités réellement consommées dans l'année : le montant attendu se recalcule à partir de la facture.
                    p.setUnitesRequises(true);
                    if (!trouvees.isEmpty()) {
                        long unites = unitesFacturees(trouvees);
                        p.setUnites(unites);
                        p.setMontantPrevu(
                            TarificationConvention.montantAnnuelMinistere(conv, annee, unites, suspensions, revisions).montantHT()
                        );
                        calculerEcart(p);
                    }
                }
                prevues.add(p);
            }
        }

        // 4. Factures émises ne correspondant à aucune période attendue (facturation en trop)
        for (FactureEntity f : reelles) {
            if (!rapprochees.contains(f.getId())) {
                FacturePrevueDTO p = base(conv, "NON_PREVUE", f.getDateFacture(), "Facture N° " + f.getNumFacture() + " hors échéancier");
                p.setMontantPrevu(BigDecimal.ZERO);
                p.setFactureCreee(true);
                p.setFactureReelleId(f.getId());
                p.setNombreFactures(1);
                p.setMontantReel(f.getMontantTotal());
                p.setEcart(f.getMontantTotal());
                p.setStatut(NON_PREVUE);
                prevues.add(p);
            }
        }
        return prevues;
    }

    /**
     * Année contractuelle (de date à date) : une facture par année dont l'échéance est atteinte, du montant annuel complet ;
     * l'année suivante est affichée « à venir » avec sa date d'échéance.
     */
    private void analyserAnneesContractuelles(
        ConventionEntity conv,
        LocalDate aujourdhui,
        List<FactureEntity> reelles,
        Set<Long> rapprochees,
        List<FacturePrevueDTO> prevues,
        List<TarificationConvention.PeriodeSuspension> suspensions,
        List<TarificationConvention.RevisionTarif> revisions
    ) {
        if (TarificationConvention.dateReference(conv) == null) {
            return;
        }
        boolean parUnites = TarificationConvention.ministereParUnites(conv);
        List<TarificationConvention.AnneeContractuelle> annees = new ArrayList<>(
            TarificationConvention.anneesContractuellesExigibles(conv, aujourdhui)
        );
        annees.add(TarificationConvention.anneeContractuelle(conv, annees.size() + 1)); // prochaine échéance
        for (TarificationConvention.AnneeContractuelle a : annees) {
            int numero = a.numero();
            boolean aVenir = a.echeance().isAfter(aujourdhui);
            FacturePrevueDTO p = base(
                conv,
                parUnites ? "ANNEE_CONTRAT_UNITES" : "ANNEE_CONTRAT_FIXE",
                a.echeance(),
                "Redevance annuelle — année " + numero + " de la convention (" + a.debut().format(JOUR) + " – " + a.fin().format(JOUR) + ")"
            );
            if (TarificationConvention.moisDusAnneeContractuelle(a, suspensions) == 0) {
                exclure(p);
                prevues.add(p);
                continue;
            }
            if (!parUnites) {
                p.setMontantPrevu(TarificationConvention.montantAnneeContractuelle(conv, numero, null, suspensions, revisions).montantHT());
            }
            List<FactureEntity> trouvees = rapprocher(
                p,
                reelles,
                f ->
                    f.getTypeFacture() == TypeFacture.NORMALE &&
                    TarificationConvention.numeroAnneeContractuelle(conv, f.getDateFacture()) == numero,
                rapprochees
            );
            if (parUnites) {
                p.setUnitesRequises(true);
                if (!trouvees.isEmpty()) {
                    long unites = unitesFacturees(trouvees);
                    p.setUnites(unites);
                    p.setMontantPrevu(
                        TarificationConvention.montantAnneeContractuelle(conv, numero, unites, suspensions, revisions).montantHT()
                    );
                    calculerEcart(p);
                }
            }
            if (aVenir && !p.isFactureCreee()) {
                p.setStatut(A_VENIR);
            }
            prevues.add(p);
        }
    }

    private static String avecSupplement(String libelle, BigDecimal supplement) {
        if (supplement == null) {
            return "";
        }
        return " + " + (libelle != null && !libelle.isBlank() ? libelle.trim() : "supplément") + " (" + supplement.toPlainString() + ")";
    }

    /** Conventions à facturer : actives, et suspendues (une suspension imputable au client laisse les mois dus). */
    private List<ConventionEntity> conventionsActives() {
        return conventionRepository.findByStatutIn(List.of(StatutConvention.ACTIVE, StatutConvention.SUSPENDUE));
    }

    private void exclure(FacturePrevueDTO p) {
        p.setStatut(EXCLUE);
        p.setMontantPrevu(BigDecimal.ZERO);
        p.setUnitesRequises(false);
        p.setDescription(p.getDescription() + " — exclue (suspension imputable à l'Agence)");
    }

    private FacturePrevueDTO base(ConventionEntity conv, String type, LocalDate date, String description) {
        FacturePrevueDTO dto = new FacturePrevueDTO();
        dto.setConventionId(conv.getId());
        dto.setNumConvention(conv.getNumConvention());
        if (conv.getClient() != null) {
            dto.setClientId(conv.getClient().getId());
            dto.setNomClient(conv.getClient().getNomClient());
        }
        dto.setCategorie(conv.getCategorieConvention() != null ? conv.getCategorieConvention().name() : null);
        dto.setTypeFacture(type);
        dto.setDatePrevue(date);
        dto.setDescription(description);
        dto.setStatut(MANQUANTE);
        dto.setNombreFactures(0);
        return dto;
    }

    /** Associe à la ligne attendue les factures réelles correspondantes (toutes : un doublon crée un écart). */
    private List<FactureEntity> rapprocher(
        FacturePrevueDTO p,
        List<FactureEntity> reelles,
        Predicate<FactureEntity> correspond,
        Set<Long> rapprochees
    ) {
        List<FactureEntity> trouvees = reelles.stream().filter(f -> !rapprochees.contains(f.getId())).filter(correspond).toList();
        if (trouvees.isEmpty()) {
            return trouvees;
        }
        trouvees.forEach(f -> rapprochees.add(f.getId()));
        p.setFactureCreee(true);
        p.setFactureReelleId(trouvees.get(0).getId());
        p.setNombreFactures(trouvees.size());
        p.setMontantReel(
            trouvees.stream().map(FactureEntity::getMontantTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add)
        );
        calculerEcart(p);
        return trouvees;
    }

    private void calculerEcart(FacturePrevueDTO p) {
        if (!p.isFactureCreee()) {
            return;
        }
        if (p.getMontantPrevu() == null || p.getMontantReel() == null) {
            p.setStatut(OK);
            return;
        }
        BigDecimal ecart = p.getMontantReel().subtract(p.getMontantPrevu());
        p.setEcart(ecart);
        p.setStatut(ecart.signum() == 0 && p.getNombreFactures() == 1 ? OK : ECART);
    }

    private long unitesFacturees(List<FactureEntity> factures) {
        long total = 0;
        for (FactureEntity f : factures) {
            for (DetailFactureEntity d : detailFactureRepository.findByFactureId(f.getId())) {
                if (d.getQuantite() != null) {
                    total += d.getQuantite();
                }
            }
        }
        return total;
    }
}
