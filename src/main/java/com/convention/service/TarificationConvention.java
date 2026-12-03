package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.BaseAnnuelle;
import com.convention.domain.enumeration.CauseSuspension;
import com.convention.domain.enumeration.SousTypeMinistere;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Règles de tarification des conventions ANRPTS, sans dépendance Spring.
 * Utilisées à la fois par la génération des factures et par la surveillance,
 * pour garantir que le montant facturé est exactement le montant attendu.
 */
public final class TarificationConvention {

    /** Jour limite : signée avant le 15, le mois de signature est facturable. */
    public static final int SEUIL_JOUR_MOIS = 15;

    private static final BigDecimal DEUX = BigDecimal.valueOf(2);

    private TarificationConvention() {}

    /** Taux de TVA appliqué aux factures de l'Agence (en %). Les montants des conventions sont hors taxes. */
    public static final BigDecimal TAUX_TVA = BigDecimal.valueOf(16);

    /** Une ligne de facture : quantité × prix unitaire. */
    public record Tranche(BigDecimal prixUnitaire, long quantite) {
        public BigDecimal montantHT() {
            return scale(prixUnitaire.multiply(BigDecimal.valueOf(quantite)));
        }
    }

    /** Montant HT, prix unitaire de base et quantité totale, avec le détail par tranche. */
    public record Montant(BigDecimal montantHT, BigDecimal prixUnitaire, long quantite, List<Tranche> tranches) {
        static Montant de(List<Tranche> tranches) {
            BigDecimal total = tranches.stream().map(Tranche::montantHT).reduce(BigDecimal.ZERO, BigDecimal::add);
            long qte = tranches.stream().mapToLong(Tranche::quantite).sum();
            return new Montant(scale(total), tranches.get(0).prixUnitaire(), qte, tranches);
        }
    }

    /**
     * Date de référence de la règle du 15 pour la facturation récurrente : la date de début du service,
     * à défaut la date de signature.
     */
    public static LocalDate dateReference(ConventionEntity conv) {
        return conv.getDateDebutConv() != null ? conv.getDateDebutConv() : conv.getDateSignConv();
    }

    /**
     * Premier mois facturable selon la règle du 15 :
     * signée avant le 15 → le mois de signature compte ; le 15 ou après → le mois suivant.
     */
    public static LocalDate premierMoisFacturable(LocalDate dateSignature) {
        if (dateSignature.getDayOfMonth() < SEUIL_JOUR_MOIS) {
            return dateSignature.withDayOfMonth(1);
        }
        return dateSignature.plusMonths(1).withDayOfMonth(1);
    }

    /** Liste des mois facturables (1er du mois) de la signature jusqu'au mois de {@code jusqua} inclus. */
    public static List<LocalDate> moisFacturables(LocalDate dateSignature, LocalDate jusqua) {
        List<LocalDate> mois = new ArrayList<>();
        if (dateSignature == null || jusqua == null) {
            return mois;
        }
        LocalDate courant = premierMoisFacturable(dateSignature);
        LocalDate fin = jusqua.withDayOfMonth(1);
        while (!courant.isAfter(fin)) {
            mois.add(courant);
            courant = courant.plusMonths(1);
        }
        return mois;
    }

    /** Années facturables pour une convention annuelle (ministères), selon la même règle du 15. */
    public static List<Integer> anneesFacturables(LocalDate dateSignature, LocalDate jusqua) {
        List<Integer> annees = new ArrayList<>();
        if (dateSignature == null || jusqua == null) {
            return annees;
        }
        int debut = premierMoisFacturable(dateSignature).getYear();
        for (int a = debut; a <= jusqua.getYear(); a++) {
            annees.add(a);
        }
        return annees;
    }

    /** Tranche du montant initial payable à la signature : la valeur saisie, à défaut la moitié. */
    public static BigDecimal montantSignature(ConventionEntity conv) {
        if (conv.getMontantASignature() != null) {
            return scale(conv.getMontantASignature());
        }
        return conv.getMontantInitial() != null ? conv.getMontantInitial().divide(DEUX, 2, RoundingMode.HALF_UP) : null;
    }

    /** Tranche payable à la livraison du service : la valeur saisie, à défaut le reste du montant initial. */
    public static BigDecimal montantLivraison(ConventionEntity conv) {
        if (conv.getMontantALivraison() != null) {
            return scale(conv.getMontantALivraison());
        }
        if (conv.getMontantInitial() == null) {
            return null;
        }
        BigDecimal premiere = montantSignature(conv);
        return scale(conv.getMontantInitial()).subtract(premiere != null ? premiere : BigDecimal.ZERO);
    }

    /** Montant supplémentaire (hors partage 50/50) exigible en entier à la signature ; null s'il n'y en a pas. */
    public static BigDecimal supplementSignature(ConventionEntity conv) {
        return positif(conv.getMontantSupplementSignature());
    }

    /** Montant supplémentaire (hors partage 50/50) exigible en entier à la livraison du service ; null s'il n'y en a pas. */
    public static BigDecimal supplementLivraison(ConventionEntity conv) {
        return positif(conv.getMontantSupplementLivraison());
    }

    /** Total dû à la signature : tranche du montant initial + supplément ; null si rien n'est dû. */
    public static BigDecimal totalSignature(ConventionEntity conv) {
        return somme(montantSignature(conv), supplementSignature(conv));
    }

    /** Total dû à la livraison du service : tranche du montant initial + supplément ; null si rien n'est dû. */
    public static BigDecimal totalLivraison(ConventionEntity conv) {
        return somme(montantLivraison(conv), supplementLivraison(conv));
    }

    private static BigDecimal positif(BigDecimal v) {
        return v != null && v.signum() > 0 ? scale(v) : null;
    }

    private static BigDecimal somme(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return null;
        }
        return scale(nvl(a).add(nvl(b)));
    }

    /**
     * Opérateurs télécom : redevance mensuelle selon les unités consommées.
     * Les unités jusqu'au seuil sont au prix de base ; seules les unités au-delà du seuil sont au prix réduit.
     * Atteindre le seuil sans le dépasser ne donne droit à aucune réduction.
     * Ex. : prix 10, seuil 1000, prix réduit 8, 1200 unités → 1000 × 10 + 200 × 8 = 11 600.
     */
    public static Montant montantTelecom(ConventionEntity conv, long unites) {
        BigDecimal prixBase = nvl(conv.getPrixUnitaireBase());
        Integer seuil = conv.getSeuilUnites();
        if (seuil != null && conv.getPrixUnitaireReduit() != null && unites > seuil) {
            return Montant.de(List.of(new Tranche(prixBase, seuil), new Tranche(conv.getPrixUnitaireReduit(), unites - seuil)));
        }
        return Montant.de(List.of(new Tranche(prixBase, unites)));
    }

    /** Banques : montant fixe mensuel. */
    public static BigDecimal montantMensuelBanque(ConventionEntity conv) {
        return scale(conv.getMontantMensuelBanque() != null ? conv.getMontantMensuelBanque() : nvl(conv.getRedevance()));
    }

    /** Le sous-type « unités × prix » facture les unités réellement consommées de l'année : elles doivent être saisies. */
    public static boolean ministereParUnites(ConventionEntity conv) {
        return conv.getSousTypeMinistere() == SousTypeMinistere.BASE_UNITES_ANNUELLES;
    }

    /**
     * Nombre de mois facturables de l'année : 12, sauf la première année, comptée à partir du premier mois facturable
     * (règle du 15 appliquée à la date de début du service).
     */
    public static int moisFacturablesDansAnnee(int annee, LocalDate dateReference) {
        if (dateReference == null) {
            return 12;
        }
        LocalDate premier = premierMoisFacturable(dateReference);
        if (premier.getYear() > annee) {
            return 0;
        }
        return premier.getYear() == annee ? 13 - premier.getMonthValue() : 12;
    }

    /**
     * Ministères : soit un montant fixe annuel, réduit au prorata des mois dus de l'année
     * (première année : mois restants ; suspension imputable à l'Agence : mois suspendus déduits),
     * chaque mois au tarif en vigueur ce mois-là (avenant de révision) ;
     * soit (unités réellement consommées dans l'année × prix unitaire en vigueur au début de l'année facturée).
     *
     * @param unites unités consommées de l'année, obligatoires pour le sous-type « unités » ; ignorées sinon.
     * @param suspensions suspensions de la convention (peut être vide).
     * @param revisions avenants de révision des tarifs signés (peut être vide).
     */
    public static Montant montantAnnuelMinistere(
        ConventionEntity conv,
        int annee,
        Long unites,
        List<PeriodeSuspension> suspensions,
        List<RevisionTarif> revisions
    ) {
        LocalDate ref = dateReference(conv);
        if (ministereParUnites(conv)) {
            int moisAnnee = moisFacturablesDansAnnee(annee, ref);
            LocalDate debut = LocalDate.of(annee, moisAnnee > 0 ? 13 - moisAnnee : 1, 1);
            ConventionEntity t = tarifEnVigueur(conv, revisions, debut);
            return Montant.de(List.of(new Tranche(nvl(t.getPrixUnitaireMinistere()), unites != null ? unites : 0L)));
        }
        int total = moisFacturablesDansAnnee(annee, ref);
        BigDecimal somme = BigDecimal.ZERO;
        for (int i = 0; i < total; i++) {
            LocalDate mois = LocalDate.of(annee, 13 - total + i, 1);
            if (moisExclu(mois, suspensions)) {
                continue;
            }
            ConventionEntity t = tarifEnVigueur(conv, revisions, mois);
            somme = somme.add(t.getMontantAnnuelFixe() != null ? t.getMontantAnnuelFixe() : nvl(t.getRedevance()));
        }
        // Somme des douzièmes des mois dus : 12 mois au même tarif = montant annuel exact.
        return Montant.de(List.of(new Tranche(somme.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP), 1)));
    }

    // ---- année contractuelle (de date à date depuis le début de la convention) ----

    /** La convention annuelle est-elle facturée par année contractuelle (montant complet, de date à date) ? */
    public static boolean parAnneeContractuelle(ConventionEntity conv) {
        return (
            conv.getBaseAnnuelle() == BaseAnnuelle.ANNEE_CONTRACTUELLE_DEBUT ||
            conv.getBaseAnnuelle() == BaseAnnuelle.ANNEE_CONTRACTUELLE_FIN
        );
    }

    /**
     * Année contractuelle n° {@code numero} (≥ 1) : du début de la convention + (numero − 1) ans à la veille de l'anniversaire suivant.
     * Échéance : premier jour (exigible au début) ou dernier jour (exigible à la fin) de cette année.
     */
    public record AnneeContractuelle(int numero, LocalDate debut, LocalDate fin, LocalDate echeance) {}

    public static AnneeContractuelle anneeContractuelle(ConventionEntity conv, int numero) {
        LocalDate ref = dateReference(conv);
        LocalDate debut = ref.plusYears(numero - 1L);
        LocalDate fin = ref.plusYears(numero).minusDays(1);
        boolean enFin = conv.getBaseAnnuelle() == BaseAnnuelle.ANNEE_CONTRACTUELLE_FIN;
        return new AnneeContractuelle(numero, debut, fin, enFin ? fin : debut);
    }

    /** Années contractuelles dont l'échéance est atteinte au {@code jusqua} inclus. */
    public static List<AnneeContractuelle> anneesContractuellesExigibles(ConventionEntity conv, LocalDate jusqua) {
        List<AnneeContractuelle> annees = new ArrayList<>();
        if (dateReference(conv) == null || jusqua == null) {
            return annees;
        }
        for (int k = 1;; k++) {
            AnneeContractuelle a = anneeContractuelle(conv, k);
            if (a.echeance().isAfter(jusqua)) {
                return annees;
            }
            annees.add(a);
        }
    }

    /**
     * Année contractuelle à laquelle se rattache une facture datée du {@code date} : la dernière dont l'échéance est atteinte
     * à cette date (0 si aucune). Une facture émise quelques jours après l'échéance reste rattachée à la bonne année.
     */
    public static int numeroAnneeContractuelle(ConventionEntity conv, LocalDate date) {
        if (dateReference(conv) == null || date == null) {
            return 0;
        }
        int k = 0;
        while (!anneeContractuelle(conv, k + 1).echeance().isAfter(date)) {
            k++;
        }
        return k;
    }

    /** Les 12 mois (1er du mois) couverts par l'année contractuelle. */
    private static List<LocalDate> moisDeAnneeContractuelle(AnneeContractuelle a) {
        List<LocalDate> mois = new ArrayList<>();
        LocalDate m = a.debut().withDayOfMonth(1);
        for (int i = 0; i < 12; i++) {
            mois.add(m.plusMonths(i));
        }
        return mois;
    }

    /** Mois dus de l'année contractuelle : 12, moins les mois exclus par une suspension imputable à l'Agence. */
    public static int moisDusAnneeContractuelle(AnneeContractuelle a, List<PeriodeSuspension> suspensions) {
        return (int) moisDeAnneeContractuelle(a).stream().filter(m -> !moisExclu(m, suspensions)).count();
    }

    /**
     * Montant d'une année contractuelle : le montant annuel fixe complet (pas de prorata de première année),
     * moins les mois exclus par une suspension imputable à l'Agence, chaque mois au tarif en vigueur (avenants) ;
     * ou, pour le sous-type « unités », unités consommées × prix en vigueur au début de l'année contractuelle.
     */
    public static Montant montantAnneeContractuelle(
        ConventionEntity conv,
        int numero,
        Long unites,
        List<PeriodeSuspension> suspensions,
        List<RevisionTarif> revisions
    ) {
        AnneeContractuelle a = anneeContractuelle(conv, numero);
        if (ministereParUnites(conv)) {
            ConventionEntity t = tarifEnVigueur(conv, revisions, a.debut());
            return Montant.de(List.of(new Tranche(nvl(t.getPrixUnitaireMinistere()), unites != null ? unites : 0L)));
        }
        BigDecimal somme = BigDecimal.ZERO;
        for (LocalDate mois : moisDeAnneeContractuelle(a)) {
            if (moisExclu(mois, suspensions)) {
                continue;
            }
            ConventionEntity t = tarifEnVigueur(conv, revisions, mois);
            somme = somme.add(t.getMontantAnnuelFixe() != null ? t.getMontantAnnuelFixe() : nvl(t.getRedevance()));
        }
        return Montant.de(List.of(new Tranche(somme.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP), 1)));
    }

    /** Pourcentage d'une tranche du montant initial, pour les libellés (ex. « 50 % », « 79,41 % ») ; null si inconnu. */
    public static String pourcentageDuMontantInitial(ConventionEntity conv, BigDecimal tranche) {
        if (tranche == null || conv.getMontantInitial() == null || conv.getMontantInitial().signum() == 0) {
            return null;
        }
        BigDecimal pct = tranche
            .multiply(BigDecimal.valueOf(100))
            .divide(conv.getMontantInitial(), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros();
        return pct.toPlainString().replace('.', ',') + " %";
    }

    /**
     * Révision des tarifs par avenant signé, applicable à partir de sa date de signature :
     * le mois de la signature est facturé au nouveau tarif. {@code null} = valeur inchangée.
     */
    public record RevisionTarif(
        LocalDate dateEffet,
        BigDecimal prixUnitaireBase,
        Integer seuilUnites,
        BigDecimal prixUnitaireReduit,
        BigDecimal montantMensuelBanque,
        BigDecimal montantAnnuelFixe,
        BigDecimal prixUnitaireMinistere
    ) {
        public static RevisionTarif de(com.convention.domain.AvenantEntity a) {
            return new RevisionTarif(
                a.getDateSignature(),
                a.getNouveauPrixUnitaireBase(),
                a.getNouveauSeuilUnites(),
                a.getNouveauPrixUnitaireReduit(),
                a.getNouveauMontantMensuelBanque(),
                a.getNouveauMontantAnnuelFixe(),
                a.getNouveauPrixUnitaireMinistere()
            );
        }
    }

    /**
     * Tarifs de la convention en vigueur pour le mois de {@code mois} : ceux du contrat,
     * remplacés successivement par ceux des avenants signés au plus tard à la fin de ce mois.
     * Renvoie une copie ; la convention n'est pas modifiée.
     */
    public static ConventionEntity tarifEnVigueur(ConventionEntity conv, List<RevisionTarif> revisions, LocalDate mois) {
        if (revisions == null || revisions.isEmpty() || mois == null) {
            return conv;
        }
        LocalDate finMois = mois.withDayOfMonth(mois.lengthOfMonth());
        ConventionEntity t = copieTarifs(conv);
        revisions
            .stream()
            .filter(r -> r.dateEffet() != null && !r.dateEffet().isAfter(finMois))
            .sorted(java.util.Comparator.comparing(RevisionTarif::dateEffet))
            .forEach(r -> {
                if (r.prixUnitaireBase() != null) t.setPrixUnitaireBase(r.prixUnitaireBase());
                if (r.seuilUnites() != null) t.setSeuilUnites(r.seuilUnites());
                if (r.prixUnitaireReduit() != null) t.setPrixUnitaireReduit(r.prixUnitaireReduit());
                if (r.montantMensuelBanque() != null) t.setMontantMensuelBanque(r.montantMensuelBanque());
                if (r.montantAnnuelFixe() != null) t.setMontantAnnuelFixe(r.montantAnnuelFixe());
                if (r.prixUnitaireMinistere() != null) t.setPrixUnitaireMinistere(r.prixUnitaireMinistere());
            });
        return t;
    }

    private static ConventionEntity copieTarifs(ConventionEntity c) {
        ConventionEntity t = new ConventionEntity();
        t.setId(c.getId());
        t.setNumConvention(c.getNumConvention());
        t.setCategorieConvention(c.getCategorieConvention());
        t.setSousTypeMinistere(c.getSousTypeMinistere());
        t.setBaseAnnuelle(c.getBaseAnnuelle());
        t.setDateSignConv(c.getDateSignConv());
        t.setDateDebutConv(c.getDateDebutConv());
        t.setRedevance(c.getRedevance());
        t.setPrixUnitaireBase(c.getPrixUnitaireBase());
        t.setSeuilUnites(c.getSeuilUnites());
        t.setPrixUnitaireReduit(c.getPrixUnitaireReduit());
        t.setMontantMensuelBanque(c.getMontantMensuelBanque());
        t.setMontantAnnuelFixe(c.getMontantAnnuelFixe());
        t.setNombreUnitesAnnuel(c.getNombreUnitesAnnuel());
        t.setPrixUnitaireMinistere(c.getPrixUnitaireMinistere());
        return t;
    }

    /** Mois dus de l'année : mois facturables (règle du 15 sur le début du service) non exclus par une suspension imputable à l'Agence. */
    public static int moisDusDansAnnee(int annee, LocalDate dateReference, List<PeriodeSuspension> suspensions) {
        int total = moisFacturablesDansAnnee(annee, dateReference);
        int dus = 0;
        for (int i = 0; i < total; i++) {
            if (!moisExclu(LocalDate.of(annee, 13 - total + i, 1), suspensions)) {
                dus++;
            }
        }
        return dus;
    }

    /** Période de suspension ; {@code fin == null} = suspension en cours. */
    public record PeriodeSuspension(LocalDate debut, LocalDate fin, CauseSuspension cause) {}

    /**
     * Un mois est exclu de la facturation s'il tombe dans une suspension imputable à l'Agence.
     * Règle du 15, comme pour la signature :
     * suspendue avant le 15 → ce mois n'est pas facturé ; le 15 ou après → ce mois est facturé, l'exclusion commence le mois suivant.
     * Réactivée avant le 15 → ce mois est facturé ; le 15 ou après → ce mois reste exclu, la facturation reprend le mois suivant.
     * Les suspensions imputables au client n'excluent rien : les mois restent dus.
     */
    public static boolean moisExclu(LocalDate mois, List<PeriodeSuspension> suspensions) {
        if (mois == null || suspensions == null) {
            return false;
        }
        LocalDate m = mois.withDayOfMonth(1);
        for (PeriodeSuspension s : suspensions) {
            if (s.cause() != CauseSuspension.AGENCE || s.debut() == null) {
                continue;
            }
            LocalDate premierExclu = premierMoisFacturable(s.debut());
            LocalDate reprise = s.fin() == null ? null : premierMoisFacturable(s.fin());
            if (!m.isBefore(premierExclu) && (reprise == null || m.isBefore(reprise))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Une année (ministères) est exclue seulement si tous ses mois facturables sont exclus par une suspension imputable à l'Agence.
     * Sinon l'année reste due en entier.
     */
    public static boolean anneeExclue(int annee, LocalDate dateSignature, List<PeriodeSuspension> suspensions) {
        LocalDate debut = LocalDate.of(annee, 1, 1);
        if (dateSignature != null && premierMoisFacturable(dateSignature).isAfter(debut)) {
            debut = premierMoisFacturable(dateSignature);
        }
        if (debut.getYear() != annee) {
            return false;
        }
        for (LocalDate m = debut; m.getYear() == annee; m = m.plusMonths(1)) {
            if (!moisExclu(m, suspensions)) {
                return false;
            }
        }
        return true;
    }

    public static boolean memeMois(LocalDate a, LocalDate b) {
        return a != null && b != null && YearMonth.from(a).equals(YearMonth.from(b));
    }

    public static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
