package com.convention.service.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Facture attendue d'une convention, rapprochée des factures réellement émises.
 * statut : OK, MANQUANTE, ECART, A_VENIR (solde sans date de livraison), NON_PREVUE (facture en trop).
 */
public class FacturePrevueDTO {

    private Long conventionId;
    private Long numConvention;
    private Long clientId;
    private String nomClient;
    private String categorie;
    private String typeFacture;
    private LocalDate datePrevue;
    private BigDecimal montantPrevu;
    private String description;
    private boolean factureCreee;
    private Long factureReelleId;
    private Integer nombreFactures;
    private Long unites;
    private BigDecimal montantReel;
    private BigDecimal ecart;
    private String statut;
    private boolean unitesRequises;

    public Long getConventionId() {
        return conventionId;
    }

    public void setConventionId(Long conventionId) {
        this.conventionId = conventionId;
    }

    public Long getNumConvention() {
        return numConvention;
    }

    public void setNumConvention(Long numConvention) {
        this.numConvention = numConvention;
    }

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public String getNomClient() {
        return nomClient;
    }

    public void setNomClient(String nomClient) {
        this.nomClient = nomClient;
    }

    public String getCategorie() {
        return categorie;
    }

    public void setCategorie(String categorie) {
        this.categorie = categorie;
    }

    public String getTypeFacture() {
        return typeFacture;
    }

    public void setTypeFacture(String typeFacture) {
        this.typeFacture = typeFacture;
    }

    public LocalDate getDatePrevue() {
        return datePrevue;
    }

    public void setDatePrevue(LocalDate datePrevue) {
        this.datePrevue = datePrevue;
    }

    public BigDecimal getMontantPrevu() {
        return montantPrevu;
    }

    public void setMontantPrevu(BigDecimal montantPrevu) {
        this.montantPrevu = montantPrevu;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isFactureCreee() {
        return factureCreee;
    }

    public void setFactureCreee(boolean factureCreee) {
        this.factureCreee = factureCreee;
    }

    public Long getFactureReelleId() {
        return factureReelleId;
    }

    public void setFactureReelleId(Long factureReelleId) {
        this.factureReelleId = factureReelleId;
    }

    public Integer getNombreFactures() {
        return nombreFactures;
    }

    public void setNombreFactures(Integer nombreFactures) {
        this.nombreFactures = nombreFactures;
    }

    public Long getUnites() {
        return unites;
    }

    public void setUnites(Long unites) {
        this.unites = unites;
    }

    public BigDecimal getMontantReel() {
        return montantReel;
    }

    public void setMontantReel(BigDecimal montantReel) {
        this.montantReel = montantReel;
    }

    public BigDecimal getEcart() {
        return ecart;
    }

    public void setEcart(BigDecimal ecart) {
        this.ecart = ecart;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public boolean isUnitesRequises() {
        return unitesRequises;
    }

    public void setUnitesRequises(boolean unitesRequises) {
        this.unitesRequises = unitesRequises;
    }
}
