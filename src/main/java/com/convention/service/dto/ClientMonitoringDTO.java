package com.convention.service.dto;

import java.math.BigDecimal;

/**
 * Synthèse de surveillance de la facturation d'un client (toutes conventions actives confondues).
 */
public class ClientMonitoringDTO {

    private Long clientId;
    private String nomClient;
    private String categorie;
    private int nombreConventions;
    private int nombrePrevues;
    private int nombreCreees;
    private int nombreManquantes;
    private int nombreEcarts;
    private BigDecimal montantPrevu;
    private BigDecimal montantFacture;
    private BigDecimal ecart;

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

    public int getNombreConventions() {
        return nombreConventions;
    }

    public void setNombreConventions(int nombreConventions) {
        this.nombreConventions = nombreConventions;
    }

    public int getNombrePrevues() {
        return nombrePrevues;
    }

    public void setNombrePrevues(int nombrePrevues) {
        this.nombrePrevues = nombrePrevues;
    }

    public int getNombreCreees() {
        return nombreCreees;
    }

    public void setNombreCreees(int nombreCreees) {
        this.nombreCreees = nombreCreees;
    }

    public int getNombreManquantes() {
        return nombreManquantes;
    }

    public void setNombreManquantes(int nombreManquantes) {
        this.nombreManquantes = nombreManquantes;
    }

    public int getNombreEcarts() {
        return nombreEcarts;
    }

    public void setNombreEcarts(int nombreEcarts) {
        this.nombreEcarts = nombreEcarts;
    }

    public BigDecimal getMontantPrevu() {
        return montantPrevu;
    }

    public void setMontantPrevu(BigDecimal montantPrevu) {
        this.montantPrevu = montantPrevu;
    }

    public BigDecimal getMontantFacture() {
        return montantFacture;
    }

    public void setMontantFacture(BigDecimal montantFacture) {
        this.montantFacture = montantFacture;
    }

    public BigDecimal getEcart() {
        return ecart;
    }

    public void setEcart(BigDecimal ecart) {
        this.ecart = ecart;
    }
}
