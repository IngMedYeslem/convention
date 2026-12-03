package com.convention.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serializable;
import java.time.Instant;

/**
 * Données officielles de l'Agence imprimées sur la facture et la lettre de paiement
 * (une seule ligne, id = 1), modifiables depuis l'interface.
 */
@Entity
@Table(name = "parametre_agence")
public class ParametreAgenceEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final long ID_UNIQUE = 1L;

    @Id
    @Column(name = "id")
    private Long id;

    @Size(max = 50)
    @Column(name = "nif", length = 50)
    private String nif;

    @Size(max = 255)
    @Column(name = "adresse", length = 255)
    private String adresse;

    @Size(max = 50)
    @Column(name = "telephone", length = 50)
    private String telephone;

    @Size(max = 100)
    @Column(name = "email", length = 100)
    private String email;

    @Size(max = 50)
    @Column(name = "compte_tresor", length = 50)
    private String compteTresor;

    @Size(max = 50)
    @Column(name = "compte_operation", length = 50)
    private String compteOperation;

    /** Vrai tant que les valeurs provisoires n'ont pas été remplacées par les données réelles. */
    @Column(name = "provisoire")
    private Boolean provisoire;

    @Column(name = "date_modification")
    private Instant dateModification;

    @Column(name = "modifie_par", length = 50)
    private String modifiePar;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNIF() {
        return nif;
    }

    public void setNIF(String nif) {
        this.nif = nif;
    }

    public String getAdresse() {
        return adresse;
    }

    public void setAdresse(String adresse) {
        this.adresse = adresse;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCompteTresor() {
        return compteTresor;
    }

    public void setCompteTresor(String compteTresor) {
        this.compteTresor = compteTresor;
    }

    public String getCompteOperation() {
        return compteOperation;
    }

    public void setCompteOperation(String compteOperation) {
        this.compteOperation = compteOperation;
    }

    public Boolean getProvisoire() {
        return provisoire;
    }

    public void setProvisoire(Boolean provisoire) {
        this.provisoire = provisoire;
    }

    public Instant getDateModification() {
        return dateModification;
    }

    public void setDateModification(Instant dateModification) {
        this.dateModification = dateModification;
    }

    public String getModifiePar() {
        return modifiePar;
    }

    public void setModifiePar(String modifiePar) {
        this.modifiePar = modifiePar;
    }
}
