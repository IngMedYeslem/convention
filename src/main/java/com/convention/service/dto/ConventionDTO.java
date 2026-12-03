package com.convention.service.dto;

import com.convention.domain.enumeration.BaseAnnuelle;
import com.convention.domain.enumeration.CategorieConvention;
import com.convention.domain.enumeration.EtapeApprobation;
import com.convention.domain.enumeration.PeriodeEcheance;
import com.convention.domain.enumeration.SousTypeMinistere;
import com.convention.domain.enumeration.StatutConvention;
import com.convention.domain.enumeration.TypeConvention;
import jakarta.validation.constraints.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A DTO for the {@link com.convention.domain.ConventionEntity} entity.
 */
@SuppressWarnings("common-java:DuplicatedBlocks")
public class ConventionDTO implements Serializable {

    private Long id;

    @NotNull
    private Long numConvention;

    @NotNull
    private LocalDate dateSignConv;

    @NotNull
    private LocalDate dateDebutConv;

    @NotNull
    private PeriodeEcheance periodeEcheance;

    @NotNull
    @DecimalMin(value = "0")
    private BigDecimal redevance;

    @NotNull
    @Size(max = 100)
    private String nomResponsable;

    @NotNull
    private StatutConvention statut;

    private Instant dateCreation;

    private Instant dateModification;

    @NotNull
    private ClientDTO client;

    private TypeConvention typeConvention;

    @Size(max = 500)
    private String objet;

    @Size(max = 200)
    private String directionResponsable;

    @Size(max = 200)
    private String referenceJuridique;

    @Size(max = 100)
    private String numeroEngagement;

    private java.time.LocalDate dateVisaControleur;

    @DecimalMin(value = "0")
    private java.math.BigDecimal valeurTotale;

    private Boolean renouvelable;

    private Integer nombreRenouvellements;

    private String conditionsResiliation;

    private String penalites;

    private EtapeApprobation etapeApprobation;

    @Size(max = 500)
    private String commentaireRejet;

    private Long createdByUniteId;

    private String createdByUniteNom;

    private CategorieConvention categorieConvention;

    @DecimalMin(value = "0")
    private BigDecimal montantInitial;

    @DecimalMin(value = "0")
    private BigDecimal montantASignature;

    @DecimalMin(value = "0")
    private BigDecimal montantALivraison;

    @DecimalMin(value = "0")
    private BigDecimal montantSupplementSignature;

    @jakarta.validation.constraints.Size(max = 200)
    private String libelleSupplementSignature;

    @DecimalMin(value = "0")
    private BigDecimal montantSupplementLivraison;

    @jakarta.validation.constraints.Size(max = 200)
    private String libelleSupplementLivraison;

    private java.time.LocalDate dateLivraisonService;

    // Télécom
    @DecimalMin(value = "0")
    private BigDecimal prixUnitaireBase;

    private Integer seuilUnites;

    @DecimalMin(value = "0")
    private BigDecimal prixUnitaireReduit;

    // Banque
    @DecimalMin(value = "0")
    private BigDecimal montantMensuelBanque;

    // Ministère
    private SousTypeMinistere sousTypeMinistere;

    private BaseAnnuelle baseAnnuelle;

    @DecimalMin(value = "0")
    private BigDecimal montantAnnuelFixe;

    private Integer nombreUnitesAnnuel;

    @DecimalMin(value = "0")
    private BigDecimal prixUnitaireMinistere;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getNumConvention() {
        return numConvention;
    }

    public void setNumConvention(Long numConvention) {
        this.numConvention = numConvention;
    }

    public LocalDate getDateSignConv() {
        return dateSignConv;
    }

    public void setDateSignConv(LocalDate dateSignConv) {
        this.dateSignConv = dateSignConv;
    }

    public LocalDate getDateDebutConv() {
        return dateDebutConv;
    }

    public void setDateDebutConv(LocalDate dateDebutConv) {
        this.dateDebutConv = dateDebutConv;
    }

    public PeriodeEcheance getPeriodeEcheance() {
        return periodeEcheance;
    }

    public void setPeriodeEcheance(PeriodeEcheance periodeEcheance) {
        this.periodeEcheance = periodeEcheance;
    }

    public BigDecimal getRedevance() {
        return redevance;
    }

    public void setRedevance(BigDecimal redevance) {
        this.redevance = redevance;
    }

    public String getNomResponsable() {
        return nomResponsable;
    }

    public void setNomResponsable(String nomResponsable) {
        this.nomResponsable = nomResponsable;
    }

    public StatutConvention getStatut() {
        return statut;
    }

    public void setStatut(StatutConvention statut) {
        this.statut = statut;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(Instant dateCreation) {
        this.dateCreation = dateCreation;
    }

    public Instant getDateModification() {
        return dateModification;
    }

    public void setDateModification(Instant dateModification) {
        this.dateModification = dateModification;
    }

    public ClientDTO getClient() {
        return client;
    }

    public void setClient(ClientDTO client) {
        this.client = client;
    }

    public TypeConvention getTypeConvention() {
        return typeConvention;
    }

    public void setTypeConvention(TypeConvention typeConvention) {
        this.typeConvention = typeConvention;
    }

    public String getObjet() {
        return objet;
    }

    public void setObjet(String objet) {
        this.objet = objet;
    }

    public String getDirectionResponsable() {
        return directionResponsable;
    }

    public void setDirectionResponsable(String directionResponsable) {
        this.directionResponsable = directionResponsable;
    }

    public String getReferenceJuridique() {
        return referenceJuridique;
    }

    public void setReferenceJuridique(String referenceJuridique) {
        this.referenceJuridique = referenceJuridique;
    }

    public String getNumeroEngagement() {
        return numeroEngagement;
    }

    public void setNumeroEngagement(String numeroEngagement) {
        this.numeroEngagement = numeroEngagement;
    }

    public java.time.LocalDate getDateVisaControleur() {
        return dateVisaControleur;
    }

    public void setDateVisaControleur(java.time.LocalDate dateVisaControleur) {
        this.dateVisaControleur = dateVisaControleur;
    }

    public java.math.BigDecimal getValeurTotale() {
        return valeurTotale;
    }

    public void setValeurTotale(java.math.BigDecimal valeurTotale) {
        this.valeurTotale = valeurTotale;
    }

    public Boolean getRenouvelable() {
        return renouvelable;
    }

    public void setRenouvelable(Boolean renouvelable) {
        this.renouvelable = renouvelable;
    }

    public Integer getNombreRenouvellements() {
        return nombreRenouvellements;
    }

    public void setNombreRenouvellements(Integer nombreRenouvellements) {
        this.nombreRenouvellements = nombreRenouvellements;
    }

    public String getConditionsResiliation() {
        return conditionsResiliation;
    }

    public void setConditionsResiliation(String conditionsResiliation) {
        this.conditionsResiliation = conditionsResiliation;
    }

    public String getPenalites() {
        return penalites;
    }

    public void setPenalites(String penalites) {
        this.penalites = penalites;
    }

    public EtapeApprobation getEtapeApprobation() {
        return etapeApprobation;
    }

    public void setEtapeApprobation(EtapeApprobation etapeApprobation) {
        this.etapeApprobation = etapeApprobation;
    }

    public String getCommentaireRejet() {
        return commentaireRejet;
    }

    public void setCommentaireRejet(String commentaireRejet) {
        this.commentaireRejet = commentaireRejet;
    }

    public Long getCreatedByUniteId() {
        return createdByUniteId;
    }

    public void setCreatedByUniteId(Long createdByUniteId) {
        this.createdByUniteId = createdByUniteId;
    }

    public String getCreatedByUniteNom() {
        return createdByUniteNom;
    }

    public void setCreatedByUniteNom(String createdByUniteNom) {
        this.createdByUniteNom = createdByUniteNom;
    }

    public CategorieConvention getCategorieConvention() {
        return categorieConvention;
    }

    public void setCategorieConvention(CategorieConvention categorieConvention) {
        this.categorieConvention = categorieConvention;
    }

    public BigDecimal getMontantInitial() {
        return montantInitial;
    }

    public void setMontantInitial(BigDecimal montantInitial) {
        this.montantInitial = montantInitial;
    }

    public BigDecimal getMontantASignature() {
        return montantASignature;
    }

    public void setMontantASignature(BigDecimal montantASignature) {
        this.montantASignature = montantASignature;
    }

    public BigDecimal getMontantSupplementSignature() {
        return montantSupplementSignature;
    }

    public void setMontantSupplementSignature(BigDecimal montantSupplementSignature) {
        this.montantSupplementSignature = montantSupplementSignature;
    }

    public String getLibelleSupplementSignature() {
        return libelleSupplementSignature;
    }

    public void setLibelleSupplementSignature(String libelleSupplementSignature) {
        this.libelleSupplementSignature = libelleSupplementSignature;
    }

    public BigDecimal getMontantSupplementLivraison() {
        return montantSupplementLivraison;
    }

    public void setMontantSupplementLivraison(BigDecimal montantSupplementLivraison) {
        this.montantSupplementLivraison = montantSupplementLivraison;
    }

    public String getLibelleSupplementLivraison() {
        return libelleSupplementLivraison;
    }

    public void setLibelleSupplementLivraison(String libelleSupplementLivraison) {
        this.libelleSupplementLivraison = libelleSupplementLivraison;
    }

    public BigDecimal getMontantALivraison() {
        return montantALivraison;
    }

    public void setMontantALivraison(BigDecimal montantALivraison) {
        this.montantALivraison = montantALivraison;
    }

    public java.time.LocalDate getDateLivraisonService() {
        return dateLivraisonService;
    }

    public void setDateLivraisonService(java.time.LocalDate dateLivraisonService) {
        this.dateLivraisonService = dateLivraisonService;
    }

    public BigDecimal getPrixUnitaireBase() {
        return prixUnitaireBase;
    }

    public void setPrixUnitaireBase(BigDecimal prixUnitaireBase) {
        this.prixUnitaireBase = prixUnitaireBase;
    }

    public Integer getSeuilUnites() {
        return seuilUnites;
    }

    public void setSeuilUnites(Integer seuilUnites) {
        this.seuilUnites = seuilUnites;
    }

    public BigDecimal getPrixUnitaireReduit() {
        return prixUnitaireReduit;
    }

    public void setPrixUnitaireReduit(BigDecimal prixUnitaireReduit) {
        this.prixUnitaireReduit = prixUnitaireReduit;
    }

    public BigDecimal getMontantMensuelBanque() {
        return montantMensuelBanque;
    }

    public void setMontantMensuelBanque(BigDecimal montantMensuelBanque) {
        this.montantMensuelBanque = montantMensuelBanque;
    }

    public BaseAnnuelle getBaseAnnuelle() {
        return baseAnnuelle;
    }

    public void setBaseAnnuelle(BaseAnnuelle baseAnnuelle) {
        this.baseAnnuelle = baseAnnuelle;
    }

    public SousTypeMinistere getSousTypeMinistere() {
        return sousTypeMinistere;
    }

    public void setSousTypeMinistere(SousTypeMinistere sousTypeMinistere) {
        this.sousTypeMinistere = sousTypeMinistere;
    }

    public BigDecimal getMontantAnnuelFixe() {
        return montantAnnuelFixe;
    }

    public void setMontantAnnuelFixe(BigDecimal montantAnnuelFixe) {
        this.montantAnnuelFixe = montantAnnuelFixe;
    }

    public Integer getNombreUnitesAnnuel() {
        return nombreUnitesAnnuel;
    }

    public void setNombreUnitesAnnuel(Integer nombreUnitesAnnuel) {
        this.nombreUnitesAnnuel = nombreUnitesAnnuel;
    }

    public BigDecimal getPrixUnitaireMinistere() {
        return prixUnitaireMinistere;
    }

    public void setPrixUnitaireMinistere(BigDecimal prixUnitaireMinistere) {
        this.prixUnitaireMinistere = prixUnitaireMinistere;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ConventionDTO)) {
            return false;
        }

        ConventionDTO conventionDTO = (ConventionDTO) o;
        if (this.id == null) {
            return false;
        }
        return Objects.equals(this.id, conventionDTO.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id);
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "ConventionDTO{" +
            "id=" + getId() +
            ", numConvention=" + getNumConvention() +
            ", dateSignConv='" + getDateSignConv() + "'" +
            ", dateDebutConv='" + getDateDebutConv() + "'" +
            ", periodeEcheance='" + getPeriodeEcheance() + "'" +
            ", redevance=" + getRedevance() +
            ", nomResponsable='" + getNomResponsable() + "'" +
            ", statut='" + getStatut() + "'" +
            ", dateCreation='" + getDateCreation() + "'" +
            ", dateModification='" + getDateModification() + "'" +
            ", client=" + getClient() +
            "}";
    }
}
