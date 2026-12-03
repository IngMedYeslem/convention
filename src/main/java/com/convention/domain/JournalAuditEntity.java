package com.convention.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;

/**
 * Journal d'audit des opérations sensibles (factures, paiements, partenaires, avenants, paramètres, comptes).
 * Écrit uniquement par le serveur, jamais modifié ni supprimé par l'application.
 */
@Entity
@Table(name = "journal_audit")
public class JournalAuditEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "date_action", nullable = false)
    private Instant dateAction;

    @Column(name = "utilisateur", length = 100, nullable = false)
    private String utilisateur;

    @Column(name = "niveau", length = 20)
    private String niveau;

    @Column(name = "objet", length = 30, nullable = false)
    private String objet;

    @Column(name = "objet_id")
    private Long objetId;

    @Column(name = "reference", length = 100)
    private String reference;

    @Column(name = "action", length = 30, nullable = false)
    private String action;

    @Column(name = "details", length = 2000)
    private String details;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Instant getDateAction() {
        return dateAction;
    }

    public void setDateAction(Instant dateAction) {
        this.dateAction = dateAction;
    }

    public String getUtilisateur() {
        return utilisateur;
    }

    public void setUtilisateur(String utilisateur) {
        this.utilisateur = utilisateur;
    }

    public String getNiveau() {
        return niveau;
    }

    public void setNiveau(String niveau) {
        this.niveau = niveau;
    }

    public String getObjet() {
        return objet;
    }

    public void setObjet(String objet) {
        this.objet = objet;
    }

    public Long getObjetId() {
        return objetId;
    }

    public void setObjetId(Long objetId) {
        this.objetId = objetId;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }
}
