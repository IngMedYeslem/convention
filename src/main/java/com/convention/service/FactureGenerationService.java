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
import com.convention.web.rest.errors.BadRequestAlertException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Génération des factures selon la catégorie de la convention :
 * <ul>
 *   <li>Toutes : montant initial en deux tranches (signature / livraison du service), moitié-moitié par défaut</li>
 *   <li>Opérateur télécom : mensuel, unités consommées ; prix réduit sur les seules unités au-delà du seuil</li>
 *   <li>Banque : mensuel, montant fixe</li>
 *   <li>Annuel : année civile (émise en janvier, prorata la première année) ou année contractuelle de date à date
 *       (montant complet, exigible au début ou à la fin de chaque année) ; montant fixe ou unités consommées × prix unitaire</li>
 * </ul>
 * La règle du 15 des redevances récurrentes part de la date de début du service (à défaut, de la signature).
 * Montants hors taxes, TVA {@link TarificationConvention#TAUX_TVA} %.
 * Chaque période ne peut être facturée qu'une seule fois (hors factures annulées).
 */
@Service
@Transactional
public class FactureGenerationService {

    private static final Logger LOG = LoggerFactory.getLogger(FactureGenerationService.class);
    private static final String ENTITY_NAME = "facture";
    private static final BigDecimal TAUX_TVA = TarificationConvention.TAUX_TVA;
    private static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MM/yyyy");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FactureRepository factureRepository;
    private final DetailFactureRepository detailFactureRepository;
    private final ConventionRepository conventionRepository;
    private final SuspensionConventionRepository suspensionRepository;
    private final ReferenceFactureService referenceFactureService;
    private final AvenantRepository avenantRepository;
    private final JournalAuditService journalAuditService;

    public FactureGenerationService(
        FactureRepository factureRepository,
        DetailFactureRepository detailFactureRepository,
        ConventionRepository conventionRepository,
        SuspensionConventionRepository suspensionRepository,
        ReferenceFactureService referenceFactureService,
        AvenantRepository avenantRepository,
        JournalAuditService journalAuditService
    ) {
        this.journalAuditService = journalAuditService;
        this.factureRepository = factureRepository;
        this.detailFactureRepository = detailFactureRepository;
        this.conventionRepository = conventionRepository;
        this.suspensionRepository = suspensionRepository;
        this.referenceFactureService = referenceFactureService;
        this.avenantRepository = avenantRepository;
    }

    public LocalDate premierMoisFacturable(LocalDate dateSignature) {
        return TarificationConvention.premierMoisFacturable(dateSignature);
    }

    /** Facture de la signature : première moitié du montant initial, plus le supplément payable à la signature. */
    public FactureEntity genererFactureSignature(Long conventionId) {
        ConventionEntity conv = findConvention(conventionId);
        BigDecimal montant = TarificationConvention.montantSignature(conv);
        BigDecimal supplement = TarificationConvention.supplementSignature(conv);
        if (montant == null && supplement == null) {
            throw erreur(
                "La convention " + conv.getNumConvention() + " n'a pas de montant initial",
                "montantinitialabsent",
                "num",
                conv.getNumConvention()
            );
        }
        verifierAbsence(
            conv,
            f -> f.getTypeFacture() == TypeFacture.ACOMPTE,
            "L'acompte de signature est déjà facturé",
            "acomptedejafacture",
            ""
        );

        LocalDate date = conv.getDateSignConv() != null ? conv.getDateSignConv() : LocalDate.now();
        String pct = TarificationConvention.pourcentageDuMontantInitial(conv, montant);
        String label = "Acompte à la signature" + (pct != null ? " (" + pct + ")" : "") + " - Convention N° " + conv.getNumConvention();
        List<Ligne> lignes = new ArrayList<>();
        if (montant != null) {
            lignes.add(ligne(label, montant, 1));
        }
        if (supplement != null) {
            lignes.add(ligne(libelleSupplement(conv.getLibelleSupplementSignature(), "à la signature", conv), supplement, 1));
        }
        return creerFacture(conv, TypeFacture.ACOMPTE, date, label, lignes);
    }

    /** Facture de la livraison du service : seconde moitié du montant initial, plus le supplément payable à la livraison. */
    public FactureEntity genererFactureLivraison(Long conventionId) {
        ConventionEntity conv = findConvention(conventionId);
        BigDecimal montant = TarificationConvention.montantLivraison(conv);
        BigDecimal supplement = TarificationConvention.supplementLivraison(conv);
        if (montant == null && supplement == null) {
            throw erreur(
                "La convention " + conv.getNumConvention() + " n'a pas de montant initial",
                "montantinitialabsent",
                "num",
                conv.getNumConvention()
            );
        }
        if (conv.getDateLivraisonService() == null) {
            throw erreur("Renseignez d'abord la date de livraison du service", "livraisonabsente");
        }
        if (conv.getDateLivraisonService().isAfter(LocalDate.now())) {
            throw erreur("Le service n'est pas encore livré", "livraisonfuture");
        }
        verifierAbsence(
            conv,
            f -> f.getTypeFacture() == TypeFacture.SOLDE,
            "Le solde de livraison est déjà facturé",
            "soldedejafacture",
            ""
        );

        String pct = TarificationConvention.pourcentageDuMontantInitial(conv, montant);
        String label =
            "Solde à la livraison du service" + (pct != null ? " (" + pct + ")" : "") + " - Convention N° " + conv.getNumConvention();
        List<Ligne> lignes = new ArrayList<>();
        if (montant != null) {
            lignes.add(ligne(label, montant, 1));
        }
        if (supplement != null) {
            lignes.add(ligne(libelleSupplement(conv.getLibelleSupplementLivraison(), "à la livraison du service", conv), supplement, 1));
        }
        return creerFacture(conv, TypeFacture.SOLDE, conv.getDateLivraisonService(), label, lignes);
    }

    private static String libelleSupplement(String libelle, String echeance, ConventionEntity conv) {
        String base = libelle != null && !libelle.isBlank() ? libelle.trim() : "Montant supplémentaire " + echeance;
        return base + " (100 %) - Convention N° " + conv.getNumConvention();
    }

    /** Facture mensuelle d'un opérateur télécom à partir des unités consommées. */
    public FactureEntity genererFactureMensuelleOT(Long conventionId, long unitesConsommees, LocalDate moisFacture) {
        ConventionEntity conv = findConvention(conventionId);
        validerCategorie(conv, CategorieConvention.MENSUEL_CONSOMMATION);
        if (unitesConsommees < 0) {
            throw erreur("Le nombre d'unités ne peut pas être négatif", "unitesinvalides");
        }
        LocalDate mois = validerMoisFacturable(conv, moisFacture);
        verifierPeriodeLibre(conv, mois, false);

        ConventionEntity tarif = TarificationConvention.tarifEnVigueur(conv, revisions(conv), mois);
        TarificationConvention.Montant m = TarificationConvention.montantTelecom(tarif, unitesConsommees);
        String label = String.format(
            "Redevance télécom %s — %d unités (conv. N° %d)",
            mois.format(MOIS),
            unitesConsommees,
            conv.getNumConvention()
        );
        List<Ligne> lignes = new ArrayList<>();
        boolean palier = m.tranches().size() > 1;
        for (int i = 0; i < m.tranches().size(); i++) {
            TarificationConvention.Tranche t = m.tranches().get(i);
            String designation = !palier
                ? String.format("Redevance télécom %s — unités consommées", mois.format(MOIS))
                : i == 0
                    ? String.format("Redevance télécom %s — unités jusqu'au seuil (%d)", mois.format(MOIS), tarif.getSeuilUnites())
                    : String.format("Redevance télécom %s — unités au-delà du seuil, prix réduit", mois.format(MOIS));
            lignes.add(ligne(designation, t.prixUnitaire(), t.quantite()));
        }
        return creerFacture(conv, TypeFacture.NORMALE, mois, label, lignes);
    }

    /** Facture mensuelle fixe d'une banque. */
    public FactureEntity genererFactureMensuelleBanque(Long conventionId, LocalDate moisFacture) {
        ConventionEntity conv = findConvention(conventionId);
        validerCategorie(conv, CategorieConvention.MONTANT_FIXE_MENSUEL);
        LocalDate mois = validerMoisFacturable(conv, moisFacture);
        verifierPeriodeLibre(conv, mois, false);

        BigDecimal montant = TarificationConvention.montantMensuelBanque(
            TarificationConvention.tarifEnVigueur(conv, revisions(conv), mois)
        );
        String label = String.format("Redevance mensuelle banque %s — conv. N° %d", mois.format(MOIS), conv.getNumConvention());
        return creerFacture(conv, TypeFacture.NORMALE, mois, label, List.of(ligne(label, montant, 1)));
    }

    /**
     * Facture annuelle d'un ministère : montant fixe (au prorata des mois restants la première année)
     * ou unités réellement consommées × prix.
     *
     * @param unites unités consommées de l'année, obligatoires pour le sous-type « unités ».
     */
    public FactureEntity genererFactureAnnuelleMinistere(Long conventionId, int annee, Long unites) {
        ConventionEntity conv = findConvention(conventionId);
        validerCategorie(conv, CategorieConvention.ANNUEL);
        LocalDate ref = TarificationConvention.dateReference(conv);
        if (!TarificationConvention.anneesFacturables(ref, LocalDate.of(annee, 12, 31)).contains(annee)) {
            throw erreur("L'année " + annee + " est antérieure à la période facturable de la convention", "anneeinvalide", "annee", annee);
        }
        if (annee > LocalDate.now().getYear()) {
            throw erreur("L'année " + annee + " n'est pas encore arrivée", "anneefuture", "annee", annee);
        }
        boolean parUnites = TarificationConvention.ministereParUnites(conv);
        if (parUnites && unites == null) {
            throw erreur("Saisissez le nombre d'unités consommées de l'année", "unitesannuellesabsentes", "annee", annee);
        }
        if (unites != null && unites < 0) {
            throw erreur("Le nombre d'unités ne peut pas être négatif", "unitesinvalides");
        }
        LocalDate date = LocalDate.of(annee, 1, 1);
        List<TarificationConvention.PeriodeSuspension> suspensions = suspensions(conv);
        if (TarificationConvention.anneeExclue(annee, ref, suspensions)) {
            throw erreur(
                "L'année " + annee + " est exclue de la facturation (suspension imputable à l'Agence)",
                "anneeexclue",
                "annee",
                annee
            );
        }
        verifierPeriodeLibre(conv, date, true);

        TarificationConvention.Montant m = TarificationConvention.montantAnnuelMinistere(conv, annee, unites, suspensions, revisions(conv));
        int mois = TarificationConvention.moisDusDansAnnee(annee, ref, suspensions);
        String label;
        if (parUnites) {
            label = String.format(
                "Redevance annuelle ministère %d — %d unités consommées (conv. N° %d)",
                annee,
                m.quantite(),
                conv.getNumConvention()
            );
        } else if (mois < 12) {
            label = String.format(
                "Redevance annuelle ministère %d — prorata %d/12 mois (conv. N° %d)",
                annee,
                mois,
                conv.getNumConvention()
            );
        } else {
            label = String.format("Redevance annuelle ministère %d — conv. N° %d", annee, conv.getNumConvention());
        }
        return creerFacture(conv, TypeFacture.NORMALE, date, label, List.of(ligne(label, m.prixUnitaire(), m.quantite())));
    }

    /**
     * Facture d'une année contractuelle (de date à date depuis le début de la convention) : montant annuel complet,
     * datée de l'échéance de l'année (début ou fin selon la convention).
     *
     * @param periode une date de l'année visée : elle est rattachée à la dernière année dont l'échéance est atteinte.
     * @param unites unités consommées de l'année, obligatoires pour le sous-type « unités ».
     */
    public FactureEntity genererFactureAnneeContractuelle(Long conventionId, LocalDate periode, Long unites) {
        ConventionEntity conv = findConvention(conventionId);
        validerCategorie(conv, CategorieConvention.ANNUEL);
        if (!TarificationConvention.parAnneeContractuelle(conv)) {
            return genererFactureAnnuelleMinistere(conventionId, periode.getYear(), unites);
        }
        if (TarificationConvention.dateReference(conv) == null) {
            throw erreur("Renseignez la date de signature ou de début de la convention", "datedebutabsente");
        }
        int numero = TarificationConvention.numeroAnneeContractuelle(conv, periode);
        if (numero == 0) {
            TarificationConvention.AnneeContractuelle premiere = TarificationConvention.anneeContractuelle(conv, 1);
            throw erreur(
                "La première année contractuelle n'est exigible que le " + premiere.echeance().format(JOUR),
                "anneecontractuellenonexigible",
                "date",
                premiere.echeance().format(JOUR)
            );
        }
        TarificationConvention.AnneeContractuelle a = TarificationConvention.anneeContractuelle(conv, numero);
        if (a.echeance().isAfter(LocalDate.now())) {
            throw erreur(
                "L'année contractuelle n'est exigible que le " + a.echeance().format(JOUR),
                "anneecontractuellenonexigible",
                "date",
                a.echeance().format(JOUR)
            );
        }
        boolean parUnites = TarificationConvention.ministereParUnites(conv);
        if (parUnites && unites == null) {
            throw erreur("Saisissez le nombre d'unités consommées de l'année", "unitesannuellesabsentes", "annee", numero);
        }
        if (unites != null && unites < 0) {
            throw erreur("Le nombre d'unités ne peut pas être négatif", "unitesinvalides");
        }
        List<TarificationConvention.PeriodeSuspension> suspensions = suspensions(conv);
        int moisDus = TarificationConvention.moisDusAnneeContractuelle(a, suspensions);
        if (moisDus == 0) {
            throw erreur(
                "L'année contractuelle " + numero + " est exclue de la facturation (suspension imputable à l'Agence)",
                "anneeexclue",
                "annee",
                numero
            );
        }
        verifierAbsence(
            conv,
            f ->
                f.getTypeFacture() == TypeFacture.NORMALE &&
                TarificationConvention.numeroAnneeContractuelle(conv, f.getDateFacture()) == numero,
            "Une facture existe déjà pour cette année contractuelle",
            "periodedejafacturee",
            periodeContractuelle(a)
        );

        TarificationConvention.Montant m = TarificationConvention.montantAnneeContractuelle(
            conv,
            numero,
            unites,
            suspensions,
            revisions(conv)
        );
        String label = String.format(
            "Redevance annuelle — année %d de la convention (%s)%s — conv. N° %d",
            numero,
            periodeContractuelle(a),
            parUnites ? " — " + m.quantite() + " unités consommées" : moisDus < 12 ? " — " + moisDus + "/12 mois dus" : "",
            conv.getNumConvention()
        );
        return creerFacture(conv, TypeFacture.NORMALE, a.echeance(), label, List.of(ligne(label, m.prixUnitaire(), m.quantite())));
    }

    private static String periodeContractuelle(TarificationConvention.AnneeContractuelle a) {
        return a.debut().format(JOUR) + " – " + a.fin().format(JOUR);
    }

    /**
     * Génère la facture attendue de la période indiquée, quelle que soit la catégorie.
     * Pour un opérateur télécom, {@code unites} est obligatoire.
     */
    public FactureEntity genererPourPeriode(Long conventionId, LocalDate periode, Long unites) {
        ConventionEntity conv = findConvention(conventionId);
        if (conv.getCategorieConvention() == null) {
            throw erreur("Définissez la catégorie de la convention (télécom, banque, ministère)", "categorieabsente");
        }
        return switch (conv.getCategorieConvention()) {
            case MENSUEL_CONSOMMATION -> {
                if (unites == null) {
                    throw erreur("Saisissez le nombre d'unités consommées du mois", "unitesabsentes");
                }
                yield genererFactureMensuelleOT(conventionId, unites, periode);
            }
            case MONTANT_FIXE_MENSUEL -> genererFactureMensuelleBanque(conventionId, periode);
            case ANNUEL -> TarificationConvention.parAnneeContractuelle(conv)
                ? genererFactureAnneeContractuelle(conventionId, periode, unites)
                : genererFactureAnnuelleMinistere(conventionId, periode.getYear(), unites);
        };
    }

    // ---- factures saisies à la main ----

    /**
     * Contrôles d'une facture saisie ou modifiée à la main (hors factures annulées) :
     * motif et explication obligatoires, date non future, partenaire cohérent, convention approuvée,
     * et pour une convention dont les factures se génèrent : pas de doublon de période ni de période exclue.
     * Les prestations hors tarif et les avoirs ne comptent pas comme facture de période.
     */
    @Transactional(readOnly = true)
    public void verifierFactureManuelle(FactureEntity f, boolean creation) {
        if (f.getStatut() == StatutFacture.ANNULEE) {
            return;
        }
        MotifFactureManuelle motif = f.getMotifManuel();
        if (creation && motif == null) {
            throw erreur("Le motif de la facture manuelle est obligatoire", "manuelle.motifabsent");
        }
        if (motif != null && (f.getObservations() == null || f.getObservations().isBlank())) {
            throw erreur("Expliquez dans les observations pourquoi cette facture est saisie à la main", "manuelle.explicationabsente");
        }
        if (motif != null && (motif == MotifFactureManuelle.AVOIR) != (f.getTypeFacture() == TypeFacture.AVOIR)) {
            throw erreur("Le motif « avoir » va avec le type de facture « avoir »", "manuelle.avoirincoherent");
        }
        if (f.getDateFacture() != null && f.getDateFacture().isAfter(LocalDate.now())) {
            throw erreur("La date de la facture ne peut pas être dans le futur", "manuelle.datefuture");
        }
        if (f.getConvention() == null || f.getConvention().getId() == null) {
            return;
        }
        ConventionEntity conv = conventionRepository
            .findById(f.getConvention().getId())
            .orElseThrow(() -> erreur("Convention introuvable", "idnotfound"));
        if (f.getClient() != null && conv.getClient() != null && !conv.getClient().getId().equals(f.getClient().getId())) {
            throw erreur(
                "Le partenaire ne correspond pas à celui de la convention N° " + conv.getNumConvention(),
                "manuelle.partenaireincoherent",
                "num",
                conv.getNumConvention()
            );
        }
        if (
            conv.getStatut() != StatutConvention.ACTIVE &&
            conv.getStatut() != StatutConvention.SUSPENDUE &&
            conv.getStatut() != StatutConvention.TERMINEE
        ) {
            throw erreur(
                "La convention N° " + conv.getNumConvention() + " n'est pas facturable dans son statut actuel",
                "conventionnonfacturable",
                "num",
                conv.getNumConvention(),
                "statut",
                String.valueOf(conv.getStatut())
            );
        }
        if (
            conv.getCategorieConvention() == null ||
            motif == MotifFactureManuelle.PRESTATION_HORS_TARIF ||
            f.getTypeFacture() == TypeFacture.AVOIR ||
            f.getDateFacture() == null
        ) {
            return;
        }
        Long id = f.getId();
        LocalDate date = f.getDateFacture();
        switch (f.getTypeFacture()) {
            case ACOMPTE -> verifierAbsence(
                conv,
                id,
                x -> x.getTypeFacture() == TypeFacture.ACOMPTE,
                "L'acompte de signature est déjà facturé",
                "acomptedejafacture",
                ""
            );
            case SOLDE -> verifierAbsence(
                conv,
                id,
                x -> x.getTypeFacture() == TypeFacture.SOLDE,
                "Le solde de livraison est déjà facturé",
                "soldedejafacture",
                ""
            );
            default -> {
                if (conv.getCategorieConvention() == CategorieConvention.ANNUEL && TarificationConvention.parAnneeContractuelle(conv)) {
                    int numero = TarificationConvention.numeroAnneeContractuelle(conv, date);
                    if (numero == 0) {
                        return; // facture antérieure à la première échéance : signalée « hors échéancier » par la surveillance
                    }
                    TarificationConvention.AnneeContractuelle a = TarificationConvention.anneeContractuelle(conv, numero);
                    if (TarificationConvention.moisDusAnneeContractuelle(a, suspensions(conv)) == 0) {
                        throw erreur("Année exclue", "anneeexclue", "annee", numero);
                    }
                    verifierAbsence(
                        conv,
                        id,
                        x ->
                            x.getTypeFacture() == TypeFacture.NORMALE &&
                            TarificationConvention.numeroAnneeContractuelle(conv, x.getDateFacture()) == numero,
                        "Une facture existe déjà pour cette année contractuelle",
                        "periodedejafacturee",
                        periodeContractuelle(a)
                    );
                    return;
                }
                boolean annuel = conv.getCategorieConvention() == CategorieConvention.ANNUEL;
                List<TarificationConvention.PeriodeSuspension> susp = suspensions(conv);
                if (annuel && TarificationConvention.anneeExclue(date.getYear(), TarificationConvention.dateReference(conv), susp)) {
                    throw erreur("Année exclue", "anneeexclue", "annee", date.getYear());
                }
                if (!annuel && TarificationConvention.moisExclu(date.withDayOfMonth(1), susp)) {
                    throw erreur("Mois exclu", "moisexclu", "mois", date.format(MOIS));
                }
                verifierAbsence(
                    conv,
                    id,
                    x ->
                        x.getTypeFacture() == TypeFacture.NORMALE &&
                        x.getDateFacture() != null &&
                        (annuel
                                ? x.getDateFacture().getYear() == date.getYear()
                                : TarificationConvention.memeMois(x.getDateFacture(), date)),
                    "Une facture existe déjà pour cette période",
                    "periodedejafacturee",
                    annuel ? String.valueOf(date.getYear()) : date.format(MOIS)
                );
            }
        }
    }

    // ---- helpers ----

    /** Seules les conventions actives ou suspendues (approuvées) sont facturables. */
    private ConventionEntity findConvention(Long id) {
        ConventionEntity conv = conventionRepository.findById(id).orElseThrow(() -> erreur("Convention introuvable : " + id, "idnotfound"));
        if (conv.getStatut() != StatutConvention.ACTIVE && conv.getStatut() != StatutConvention.SUSPENDUE) {
            throw erreur(
                "La convention N° " + conv.getNumConvention() + " n'est pas facturable dans son statut actuel",
                "conventionnonfacturable",
                "num",
                conv.getNumConvention(),
                "statut",
                String.valueOf(conv.getStatut())
            );
        }
        return conv;
    }

    /** Révisions de tarifs des avenants signés, dans l'ordre de signature. */
    private List<TarificationConvention.RevisionTarif> revisions(ConventionEntity conv) {
        return avenantRepository
            .findByConventionIdAndStatutOrderByDateSignatureAsc(conv.getId(), StatutAvenant.SIGNE)
            .stream()
            .map(TarificationConvention.RevisionTarif::de)
            .toList();
    }

    private List<TarificationConvention.PeriodeSuspension> suspensions(ConventionEntity conv) {
        return suspensionRepository
            .findByConventionIdOrderByDateDebutAsc(conv.getId())
            .stream()
            .map(x -> new TarificationConvention.PeriodeSuspension(x.getDateDebut(), x.getDateFin(), x.getCause()))
            .toList();
    }

    /** Ligne de détail d'une facture à générer. */
    private record Ligne(String designation, BigDecimal prixUnitaire, long quantite) {
        BigDecimal montantHT() {
            return TarificationConvention.scale(prixUnitaire.multiply(BigDecimal.valueOf(quantite)));
        }

        BigDecimal tva() {
            return montantHT().multiply(TAUX_TVA).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
    }

    private static Ligne ligne(String designation, BigDecimal prixUnitaire, long quantite) {
        return new Ligne(designation, prixUnitaire, quantite);
    }

    private FactureEntity creerFacture(
        ConventionEntity conv,
        TypeFacture type,
        LocalDate dateFacture,
        String observations,
        List<Ligne> lignes
    ) {
        BigDecimal montantHT = lignes.stream().map(Ligne::montantHT).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tva = lignes.stream().map(Ligne::tva).reduce(BigDecimal.ZERO, BigDecimal::add);

        FactureEntity f = new FactureEntity();
        f.setNumFacture(prochainNumeroFacture());
        f.setAncienneRef(referenceFactureService.prochaine());
        f.setDateFacture(dateFacture);
        // Pas d'échéance automatique : le délai de paiement n'est pas fixe (saisie manuelle possible), sans pénalités.
        f.setTypeFacture(type);
        f.setStatut(StatutFacture.EMISE);
        f.setClient(conv.getClient());
        f.setConvention(conv);
        f.setMontantTotal(montantHT);
        f.setTva(TAUX_TVA);
        f.setMontantTTC(montantHT.add(tva));
        f.setObservations(observations);
        f.setDateCreation(Instant.now());
        f = factureRepository.save(f);

        for (Ligne l : lignes) {
            DetailFactureEntity d = new DetailFactureEntity();
            d.setDesignation(l.designation());
            d.setPrixUnitaire(l.prixUnitaire());
            d.setQuantite(Math.toIntExact(l.quantite()));
            d.setMontantHT(l.montantHT());
            d.setTauxTVA(TAUX_TVA);
            d.setMontantTVA(l.tva());
            d.setMontantTTC(l.montantHT().add(l.tva()));
            d.setFacture(f);
            detailFactureRepository.save(d);
        }

        LOG.debug("Facture {} générée pour la convention {} : {} HT", f.getNumFacture(), conv.getNumConvention(), montantHT);
        journalAuditService.tracer(
            "FACTURE",
            f.getId(),
            f.getAncienneRef(),
            "GENERATION",
            "Conv. N° " + conv.getNumConvention() + " — HT " + montantHT + " — " + f.getDateFacture() + " — " + observations
        );
        return f;
    }

    private LocalDate validerMoisFacturable(ConventionEntity conv, LocalDate moisFacture) {
        if (moisFacture == null) {
            throw erreur("Le mois à facturer est obligatoire", "moisabsent");
        }
        LocalDate mois = moisFacture.withDayOfMonth(1);
        if (mois.isAfter(LocalDate.now().withDayOfMonth(1))) {
            throw erreur("Le mois " + mois.format(MOIS) + " n'est pas encore arrivé", "moisfutur", "mois", mois.format(MOIS));
        }
        LocalDate ref = TarificationConvention.dateReference(conv);
        if (ref != null && mois.isBefore(premierMoisFacturable(ref))) {
            String premier = premierMoisFacturable(ref).format(MOIS);
            throw erreur(
                "Le mois " + mois.format(MOIS) + " n'est pas facturable (règle du 15 : premier mois = " + premier + ")",
                "moisinvalide",
                "mois",
                mois.format(MOIS),
                "premier",
                premier
            );
        }
        if (TarificationConvention.moisExclu(mois, suspensions(conv))) {
            throw erreur(
                "Le mois " + mois.format(MOIS) + " est exclu de la facturation (suspension imputable à l'Agence)",
                "moisexclu",
                "mois",
                mois.format(MOIS)
            );
        }
        return mois;
    }

    /** Refuse une deuxième facture récurrente pour la même période (mois, ou année si {@code annuel}). */
    private void verifierPeriodeLibre(ConventionEntity conv, LocalDate periode, boolean annuel) {
        verifierAbsence(
            conv,
            f ->
                f.getTypeFacture() == TypeFacture.NORMALE &&
                f.getDateFacture() != null &&
                (annuel ? f.getDateFacture().getYear() == periode.getYear() : TarificationConvention.memeMois(f.getDateFacture(), periode)),
            "Une facture existe déjà pour cette période",
            "periodedejafacturee",
            annuel ? String.valueOf(periode.getYear()) : periode.format(MOIS)
        );
    }

    private void verifierAbsence(ConventionEntity conv, Predicate<FactureEntity> existe, String message, String cle, String periode) {
        verifierAbsence(conv, null, existe, message, cle, periode);
    }

    private void verifierAbsence(
        ConventionEntity conv,
        Long idExclu,
        Predicate<FactureEntity> existe,
        String message,
        String cle,
        String periode
    ) {
        boolean doublon = factureRepository
            .findByConventionId(conv.getId())
            .stream()
            .filter(f -> f.getStatut() != StatutFacture.ANNULEE)
            .filter(f -> f.getMotifManuel() != MotifFactureManuelle.PRESTATION_HORS_TARIF && f.getTypeFacture() != TypeFacture.AVOIR)
            .filter(f -> idExclu == null || !idExclu.equals(f.getId()))
            .anyMatch(existe);
        if (doublon) {
            throw erreur(message + " (conv. N° " + conv.getNumConvention() + ")", cle, "num", conv.getNumConvention(), "periode", periode);
        }
    }

    private void validerCategorie(ConventionEntity conv, CategorieConvention attendue) {
        if (conv.getCategorieConvention() != attendue) {
            throw erreur(
                "La convention " + conv.getNumConvention() + " n'est pas de catégorie " + attendue,
                "categorieinvalide",
                "num",
                conv.getNumConvention(),
                "categorie",
                attendue.name()
            );
        }
    }

    /** Numéro AAAAMM + séquence sur 4 chiffres, basé sur le plus grand numéro du mois (pas sur un comptage). */
    private Long prochainNumeroFacture() {
        long prefixe = Long.parseLong(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM")));
        long min = prefixe * 10000;
        Long max = factureRepository.findMaxNumFactureBetween(min, min + 9999);
        return max != null ? max + 1 : min + 1;
    }

    /** Erreur traduite côté client via la clé {@code error.<cle>} ; {@code kv} = paires nom/valeur des paramètres. */
    private static BadRequestAlertException erreur(String message, String cle, Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            params.put((String) kv[i], kv[i + 1]);
        }
        return new BadRequestAlertException(message, ENTITY_NAME, cle, params);
    }

    /** Conservé pour la compatibilité de l'API : génère la facture du mois/année courant(e). */
    public FactureEntity generateFactureFromConvention(Long conventionId) {
        return genererPourPeriode(conventionId, LocalDate.now().withDayOfMonth(1), null);
    }
}
