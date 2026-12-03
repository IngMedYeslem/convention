package com.convention.domain;

import com.convention.domain.enumeration.CauseSuspension;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Historique des suspensions d'une convention. Une suspension en cours a {@code dateFin == null}.
 */
@Entity
@Table(name = "suspension_convention")
public class SuspensionConventionEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "cause", nullable = false)
    private CauseSuspension cause;

    @NotNull
    @Size(max = 500)
    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @NotNull
    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "suspendu_par", length = 50)
    private String suspenduPar;

    @Column(name = "reactive_par", length = 50)
    private String reactivePar;

    @Column(name = "date_creation")
    private Instant dateCreation;

    @NotNull
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "convention_id", nullable = false)
    private ConventionEntity convention;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public CauseSuspension getCause() {
        return cause;
    }

    public void setCause(CauseSuspension cause) {
        this.cause = cause;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public void setDateFin(LocalDate dateFin) {
        this.dateFin = dateFin;
    }

    public String getSuspenduPar() {
        return suspenduPar;
    }

    public void setSuspenduPar(String suspenduPar) {
        this.suspenduPar = suspenduPar;
    }

    public String getReactivePar() {
        return reactivePar;
    }

    public void setReactivePar(String reactivePar) {
        this.reactivePar = reactivePar;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(Instant dateCreation) {
        this.dateCreation = dateCreation;
    }

    public ConventionEntity getConvention() {
        return convention;
    }

    public void setConvention(ConventionEntity convention) {
        this.convention = convention;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof SuspensionConventionEntity s && id != null && id.equals(s.id));
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
