package com.convention.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.convention.domain.ConventionEntity;
import com.convention.domain.enumeration.BaseAnnuelle;
import com.convention.domain.enumeration.CauseSuspension;
import com.convention.domain.enumeration.SousTypeMinistere;
import com.convention.service.TarificationConvention.PeriodeSuspension;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class TarificationConventionTest {

    @Test
    void regleDu15() {
        assertThat(TarificationConvention.premierMoisFacturable(LocalDate.of(2026, 3, 14))).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(TarificationConvention.premierMoisFacturable(LocalDate.of(2026, 3, 15))).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(TarificationConvention.premierMoisFacturable(LocalDate.of(2026, 12, 20))).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(TarificationConvention.moisFacturables(LocalDate.of(2026, 1, 20), LocalDate.of(2026, 4, 3))).hasSize(3);
    }

    @Test
    void montantInitialEnDeuxMoitiesSansPerteDArrondi() {
        ConventionEntity c = new ConventionEntity();
        c.setMontantInitial(new BigDecimal("100000.01"));
        BigDecimal sig = TarificationConvention.montantSignature(c);
        BigDecimal liv = TarificationConvention.montantLivraison(c);
        assertThat(sig.add(liv)).isEqualByComparingTo("100000.01");
    }

    @Test
    void telecomPrixReduitSurLesSeulesUnitesAuDelaDuSeuil() {
        ConventionEntity c = new ConventionEntity();
        c.setPrixUnitaireBase(new BigDecimal("10"));
        c.setSeuilUnites(1000);
        c.setPrixUnitaireReduit(new BigDecimal("8"));
        assertThat(TarificationConvention.montantTelecom(c, 999).montantHT()).isEqualByComparingTo("9990");
        // Seuil atteint sans être dépassé : pas de réduction.
        assertThat(TarificationConvention.montantTelecom(c, 1000).montantHT()).isEqualByComparingTo("10000");
        // Exemple validé : 1000 × 10 + 200 × 8 = 11 600, sur deux lignes.
        TarificationConvention.Montant m = TarificationConvention.montantTelecom(c, 1200);
        assertThat(m.montantHT()).isEqualByComparingTo("11600");
        assertThat(m.quantite()).isEqualTo(1200);
        assertThat(m.tranches()).hasSize(2);
    }

    @Test
    void regleDu15PartDeLaDateDeDebutDuService() {
        ConventionEntity c = new ConventionEntity();
        c.setDateSignConv(LocalDate.of(2026, 1, 5));
        assertThat(TarificationConvention.dateReference(c)).isEqualTo(LocalDate.of(2026, 1, 5));
        c.setDateDebutConv(LocalDate.of(2026, 2, 20));
        assertThat(TarificationConvention.premierMoisFacturable(TarificationConvention.dateReference(c))).isEqualTo(
            LocalDate.of(2026, 3, 1)
        );
    }

    @Test
    void ministereFixeAuProrataLaPremiereAnnee() {
        ConventionEntity fixe = new ConventionEntity();
        fixe.setSousTypeMinistere(SousTypeMinistere.MONTANT_FIXE_ANNUEL);
        fixe.setMontantAnnuelFixe(new BigDecimal("600000"));
        fixe.setDateDebutConv(LocalDate.of(2026, 11, 3)); // novembre et décembre : 2 mois
        assertThat(TarificationConvention.montantAnnuelMinistere(fixe, 2026, null, List.of(), List.of()).montantHT()).isEqualByComparingTo(
            "100000"
        );
        assertThat(TarificationConvention.montantAnnuelMinistere(fixe, 2027, null, List.of(), List.of()).montantHT()).isEqualByComparingTo(
            "600000"
        );
        fixe.setDateDebutConv(LocalDate.of(2026, 11, 20)); // décembre seulement
        assertThat(TarificationConvention.montantAnnuelMinistere(fixe, 2026, null, List.of(), List.of()).montantHT()).isEqualByComparingTo(
            "50000"
        );
    }

    @Test
    void ministereFixeReduitDesMoisSuspendusParLAgence() {
        ConventionEntity fixe = new ConventionEntity();
        fixe.setSousTypeMinistere(SousTypeMinistere.MONTANT_FIXE_ANNUEL);
        fixe.setMontantAnnuelFixe(new BigDecimal("1200000"));
        fixe.setDateDebutConv(LocalDate.of(2025, 1, 5));
        // Suspendue le 10 mars, réactivée le 20 juin → mars à juin exclus (4 mois) : 8/12.
        List<PeriodeSuspension> agence = List.of(new PeriodeSuspension(d(2026, 3, 10), d(2026, 6, 20), CauseSuspension.AGENCE));
        assertThat(TarificationConvention.montantAnnuelMinistere(fixe, 2026, null, agence, List.of()).montantHT()).isEqualByComparingTo(
            "800000"
        );
        // Même période imputable au client : l'année reste due en entier.
        List<PeriodeSuspension> client = List.of(new PeriodeSuspension(d(2026, 3, 10), d(2026, 6, 20), CauseSuspension.CLIENT));
        assertThat(TarificationConvention.montantAnnuelMinistere(fixe, 2026, null, client, List.of()).montantHT()).isEqualByComparingTo(
            "1200000"
        );
    }

    @Test
    void avenantRevisionDesTarifsDesSaSignature() {
        ConventionEntity banque = new ConventionEntity();
        banque.setMontantMensuelBanque(new BigDecimal("50000"));
        List<TarificationConvention.RevisionTarif> rev = List.of(
            new TarificationConvention.RevisionTarif(d(2026, 5, 20), null, null, null, new BigDecimal("60000"), null, null)
        );
        assertThat(
            TarificationConvention.montantMensuelBanque(TarificationConvention.tarifEnVigueur(banque, rev, d(2026, 4, 1)))
        ).isEqualByComparingTo("50000");
        // Mois de la signature : nouveau tarif.
        assertThat(
            TarificationConvention.montantMensuelBanque(TarificationConvention.tarifEnVigueur(banque, rev, d(2026, 5, 1)))
        ).isEqualByComparingTo("60000");
        assertThat(banque.getMontantMensuelBanque()).isEqualByComparingTo("50000");

        // Ministère fixe 1 200 000 → 2 400 000 signé en juillet : 6 mois à l'ancien tarif, 6 au nouveau.
        ConventionEntity min = new ConventionEntity();
        min.setSousTypeMinistere(SousTypeMinistere.MONTANT_FIXE_ANNUEL);
        min.setMontantAnnuelFixe(new BigDecimal("1200000"));
        min.setDateDebutConv(d(2025, 1, 2));
        List<TarificationConvention.RevisionTarif> revMin = List.of(
            new TarificationConvention.RevisionTarif(d(2026, 7, 10), null, null, null, null, new BigDecimal("2400000"), null)
        );
        assertThat(TarificationConvention.montantAnnuelMinistere(min, 2026, null, List.of(), revMin).montantHT()).isEqualByComparingTo(
            "1800000"
        );
    }

    @Test
    void ministereParUnitesConsommees() {
        ConventionEntity unites = new ConventionEntity();
        unites.setSousTypeMinistere(SousTypeMinistere.BASE_UNITES_ANNUELLES);
        unites.setPrixUnitaireMinistere(new BigDecimal("250"));
        unites.setNombreUnitesAnnuel(400);
        assertThat(TarificationConvention.ministereParUnites(unites)).isTrue();
        assertThat(TarificationConvention.montantAnnuelMinistere(unites, 2026, 10L, List.of(), List.of()).montantHT()).isEqualByComparingTo(
            "2500"
        );
    }

    private static LocalDate d(int y, int m, int j) {
        return LocalDate.of(y, m, j);
    }

    @Test
    void suspensionAgenceRegleDu15AuxDeuxBouts() {
        // Suspendue le 10 mars (avant le 15) → mars exclu ; réactivée le 20 juin (après le 15) → juin exclu, reprise en juillet.
        List<PeriodeSuspension> s = List.of(new PeriodeSuspension(d(2026, 3, 10), d(2026, 6, 20), CauseSuspension.AGENCE));
        assertThat(TarificationConvention.moisExclu(d(2026, 2, 1), s)).isFalse();
        assertThat(TarificationConvention.moisExclu(d(2026, 3, 1), s)).isTrue();
        assertThat(TarificationConvention.moisExclu(d(2026, 6, 1), s)).isTrue();
        assertThat(TarificationConvention.moisExclu(d(2026, 7, 1), s)).isFalse();

        // Suspendue le 20 mars (après le 15) → mars facturé ; réactivée le 10 juin (avant le 15) → juin facturé.
        List<PeriodeSuspension> s2 = List.of(new PeriodeSuspension(d(2026, 3, 20), d(2026, 6, 10), CauseSuspension.AGENCE));
        assertThat(TarificationConvention.moisExclu(d(2026, 3, 1), s2)).isFalse();
        assertThat(TarificationConvention.moisExclu(d(2026, 4, 1), s2)).isTrue();
        assertThat(TarificationConvention.moisExclu(d(2026, 5, 1), s2)).isTrue();
        assertThat(TarificationConvention.moisExclu(d(2026, 6, 1), s2)).isFalse();
    }

    @Test
    void suspensionEnCoursEtSuspensionClient() {
        List<PeriodeSuspension> enCours = List.of(new PeriodeSuspension(d(2026, 9, 1), null, CauseSuspension.AGENCE));
        assertThat(TarificationConvention.moisExclu(d(2027, 5, 1), enCours)).isTrue();

        List<PeriodeSuspension> client = List.of(new PeriodeSuspension(d(2026, 3, 1), d(2026, 9, 1), CauseSuspension.CLIENT));
        assertThat(TarificationConvention.moisExclu(d(2026, 5, 1), client)).isFalse();
    }

    @Test
    void anneeMinistereExclueSeulementSiToutesLesMoisLeSont() {
        LocalDate signature = d(2025, 1, 5);
        List<PeriodeSuspension> partielle = List.of(new PeriodeSuspension(d(2026, 3, 1), d(2026, 9, 1), CauseSuspension.AGENCE));
        assertThat(TarificationConvention.anneeExclue(2026, signature, partielle)).isFalse();

        List<PeriodeSuspension> totale = List.of(new PeriodeSuspension(d(2025, 12, 20), d(2027, 1, 3), CauseSuspension.AGENCE));
        assertThat(TarificationConvention.anneeExclue(2026, signature, totale)).isTrue();
        assertThat(TarificationConvention.anneeExclue(2027, signature, totale)).isFalse();
    }

    /**
     * Cas réel (convention avec la Agence de promotion de l'emploi des jeunes) :
     * 70 000 (50 % signature / 50 % début du service) + 100 000 d'équipement (100 % à la signature),
     * redevance annuelle 100 000 payable à la fin de chaque année de la convention.
     */
    private static ConventionEntity conventionAnneeContractuelleFin() {
        ConventionEntity c = new ConventionEntity();
        c.setSousTypeMinistere(SousTypeMinistere.MONTANT_FIXE_ANNUEL);
        c.setBaseAnnuelle(BaseAnnuelle.ANNEE_CONTRACTUELLE_FIN);
        c.setMontantAnnuelFixe(new BigDecimal("100000"));
        c.setDateSignConv(LocalDate.of(2026, 5, 20));
        // 70 000 partagés 50/50 ; les 100 000 d'équipement, payés 100 % à la signature, sont un supplément.
        c.setMontantInitial(new BigDecimal("70000"));
        c.setMontantSupplementSignature(new BigDecimal("100000"));
        c.setLibelleSupplementSignature("Acquisition des équipements techniques");
        return c;
    }

    @Test
    void tranchesInitialesSelonLaConvention() {
        ConventionEntity c = conventionAnneeContractuelleFin();
        // Montant partagé : 35 000 + 35 000 ; supplément : 100 000 à la signature, rien à la livraison.
        assertThat(TarificationConvention.montantSignature(c)).isEqualByComparingTo("35000");
        assertThat(TarificationConvention.montantLivraison(c)).isEqualByComparingTo("35000");
        assertThat(TarificationConvention.supplementSignature(c)).isEqualByComparingTo("100000");
        assertThat(TarificationConvention.supplementLivraison(c)).isNull();
        assertThat(TarificationConvention.totalSignature(c)).isEqualByComparingTo("135000");
        assertThat(TarificationConvention.totalLivraison(c)).isEqualByComparingTo("35000");
        assertThat(TarificationConvention.pourcentageDuMontantInitial(c, TarificationConvention.montantSignature(c))).isEqualTo("50 %");
        // Supplément seul, sans montant partagé : le total à la signature est le supplément.
        ConventionEntity seul = new ConventionEntity();
        seul.setMontantSupplementSignature(new BigDecimal("100000"));
        assertThat(TarificationConvention.totalSignature(seul)).isEqualByComparingTo("100000");
        assertThat(TarificationConvention.totalLivraison(seul)).isNull();
        ConventionEntity moitie = new ConventionEntity();
        moitie.setMontantInitial(new BigDecimal("100000"));
        assertThat(TarificationConvention.pourcentageDuMontantInitial(moitie, TarificationConvention.montantSignature(moitie))).isEqualTo(
            "50 %"
        );
    }

    @Test
    void anneeContractuelleMontantCompletExigibleEnFinDAnnee() {
        ConventionEntity c = conventionAnneeContractuelleFin();
        TarificationConvention.AnneeContractuelle a1 = TarificationConvention.anneeContractuelle(c, 1);
        assertThat(a1.debut()).isEqualTo(LocalDate.of(2026, 5, 20));
        assertThat(a1.fin()).isEqualTo(LocalDate.of(2027, 5, 19));
        assertThat(a1.echeance()).isEqualTo(LocalDate.of(2027, 5, 19));
        // Rien n'est exigible avant la fin de la première année.
        assertThat(TarificationConvention.anneesContractuellesExigibles(c, LocalDate.of(2027, 5, 18))).isEmpty();
        assertThat(TarificationConvention.anneesContractuellesExigibles(c, LocalDate.of(2028, 5, 19))).hasSize(2);
        // Pas de prorata : 100 000 complets, même si la convention est signée en mai.
        assertThat(TarificationConvention.montantAnneeContractuelle(c, 1, null, List.of(), List.of()).montantHT()).isEqualByComparingTo(
            "100000"
        );
        // Une facture émise quelques jours après l'échéance reste rattachée à la bonne année.
        assertThat(TarificationConvention.numeroAnneeContractuelle(c, LocalDate.of(2027, 5, 19))).isEqualTo(1);
        assertThat(TarificationConvention.numeroAnneeContractuelle(c, LocalDate.of(2027, 6, 3))).isEqualTo(1);
        assertThat(TarificationConvention.numeroAnneeContractuelle(c, LocalDate.of(2027, 5, 18))).isZero();
        assertThat(TarificationConvention.numeroAnneeContractuelle(c, LocalDate.of(2028, 5, 19))).isEqualTo(2);
    }

    @Test
    void anneeContractuelleExigibleAuDebut() {
        ConventionEntity c = conventionAnneeContractuelleFin();
        c.setBaseAnnuelle(BaseAnnuelle.ANNEE_CONTRACTUELLE_DEBUT);
        assertThat(TarificationConvention.anneeContractuelle(c, 2).echeance()).isEqualTo(LocalDate.of(2027, 5, 20));
        assertThat(TarificationConvention.anneesContractuellesExigibles(c, LocalDate.of(2026, 5, 20))).hasSize(1);
        assertThat(TarificationConvention.numeroAnneeContractuelle(c, LocalDate.of(2027, 5, 19))).isEqualTo(1);
    }

    @Test
    void anneeContractuelleDeduitLesMoisDeSuspensionImputableALAgence() {
        ConventionEntity c = conventionAnneeContractuelleFin();
        // suspendue le 3 août 2026 (août exclu), reprise le 2 octobre 2026 (octobre facturé) : 2 mois exclus.
        List<PeriodeSuspension> s = List.of(
            new PeriodeSuspension(LocalDate.of(2026, 8, 3), LocalDate.of(2026, 10, 2), CauseSuspension.AGENCE)
        );
        assertThat(TarificationConvention.moisDusAnneeContractuelle(TarificationConvention.anneeContractuelle(c, 1), s)).isEqualTo(10);
        assertThat(TarificationConvention.montantAnneeContractuelle(c, 1, null, s, List.of()).montantHT()).isEqualByComparingTo("83333.33");
    }
}
