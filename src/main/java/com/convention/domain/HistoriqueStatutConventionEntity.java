package com.convention.domain;

import com.convention.domain.enumeration.StatutConvention;
import jakarta.persistence.*;
import java.io.Serializable;
import java.time.Instant;

/**
 * Trace de chaque changement de statut d'une convention : qui, quand, de quel statut vers quel statut.
 * Écrite par le serveur uniquement ; jamais modifiée.
 */
@Entity
@Table(name = "historique_statut_convention")
public class HistoriqueStatutConventionEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "convention_id", nullable = false)
    private Long conventionId;

    @Column(name = "action", length = 30, nullable = false)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "ancien_statut", length = 20)
    private StatutConvention ancienStatut;

    @Enumerated(EnumType.STRING)
    @Column(name = "nouveau_statut", length = 20, nullable = false)
    private StatutConvention nouveauStatut;

    @Column(name = "utilisateur", length = 100, nullable = false)
    private String utilisateur;

    @Column(name = "niveau", length = 20)
    private String niveau;

    @Column(name = "date_action", nullable = false)
    private Instant dateAction;

    @Column(name = "commentaire", length = 1000)
    private String commentaire;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getConventionId() {
        return conventionId;
    }

    public void setConventionId(Long conventionId) {
        this.conventionId = conventionId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public StatutConvention getAncienStatut() {
        return ancienStatut;
    }

    public void setAncienStatut(StatutConvention ancienStatut) {
        this.ancienStatut = ancienStatut;
    }

    public StatutConvention getNouveauStatut() {
        return nouveauStatut;
    }

    public void setNouveauStatut(StatutConvention nouveauStatut) {
        this.nouveauStatut = nouveauStatut;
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

    public Instant getDateAction() {
        return dateAction;
    }

    public void setDateAction(Instant dateAction) {
        this.dateAction = dateAction;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public void setCommentaire(String commentaire) {
        this.commentaire = commentaire;
    }
}
