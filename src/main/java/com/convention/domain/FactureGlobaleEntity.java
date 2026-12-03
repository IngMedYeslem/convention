package com.convention.domain;

import com.convention.domain.enumeration.StatutFacture;
import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Facture globale (récapitulative) : un seul document, avec sa propre référence (AAAA/FG/NNN), qui regroupe plusieurs
 * factures d'une même convention. Les factures regroupées restent les pièces de référence du contrôle de facturation ;
 * statut : émise ou annulée (« payée » se déduit des paiements des factures regroupées).
 */
@Entity
@Table(name = "facture_globale")
public class FactureGlobaleEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "reference", length = 30, nullable = false, unique = true)
    private String reference;

    @Column(name = "date_facture", nullable = false)
    private LocalDate dateFacture;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private StatutFacture statut;

    @Column(name = "montant_ht", precision = 21, scale = 2)
    private BigDecimal montantHT;

    @Column(name = "montant_tva", precision = 21, scale = 2)
    private BigDecimal montantTVA;

    @Column(name = "montant_ttc", precision = 21, scale = 2)
    private BigDecimal montantTTC;

    @Column(name = "observations", length = 1000)
    private String observations;

    @Column(name = "motif_annulation", length = 500)
    private String motifAnnulation;

    @Column(name = "date_creation")
    private Instant dateCreation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientEntity client;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "convention_id", nullable = false)
    private ConventionEntity convention;

    @ManyToMany
    @JoinTable(
        name = "facture_globale_facture",
        joinColumns = @JoinColumn(name = "facture_globale_id"),
        inverseJoinColumns = @JoinColumn(name = "facture_id")
    )
    @OrderBy("dateFacture ASC, id ASC")
    private Set<FactureEntity> factures = new LinkedHashSet<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public LocalDate getDateFacture() {
        return dateFacture;
    }

    public void setDateFacture(LocalDate dateFacture) {
        this.dateFacture = dateFacture;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public void setStatut(StatutFacture statut) {
        this.statut = statut;
    }

    public BigDecimal getMontantHT() {
        return montantHT;
    }

    public void setMontantHT(BigDecimal montantHT) {
        this.montantHT = montantHT;
    }

    public BigDecimal getMontantTVA() {
        return montantTVA;
    }

    public void setMontantTVA(BigDecimal montantTVA) {
        this.montantTVA = montantTVA;
    }

    public BigDecimal getMontantTTC() {
        return montantTTC;
    }

    public void setMontantTTC(BigDecimal montantTTC) {
        this.montantTTC = montantTTC;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    public String getMotifAnnulation() {
        return motifAnnulation;
    }

    public void setMotifAnnulation(String motifAnnulation) {
        this.motifAnnulation = motifAnnulation;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(Instant dateCreation) {
        this.dateCreation = dateCreation;
    }

    public ClientEntity getClient() {
        return client;
    }

    public void setClient(ClientEntity client) {
        this.client = client;
    }

    public ConventionEntity getConvention() {
        return convention;
    }

    public void setConvention(ConventionEntity convention) {
        this.convention = convention;
    }

    public Set<FactureEntity> getFactures() {
        return factures;
    }

    public void setFactures(Set<FactureEntity> factures) {
        this.factures = factures;
    }
}
