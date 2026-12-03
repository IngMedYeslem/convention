import { TranslateModule } from '@ngx-translate/core';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { AvenantService } from './avenant.service';
import { IAvenant } from './avenant.model';

@Component({
  selector: 'jhi-avenant-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, TranslateModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="save()">
      <h6>{{ 'ui.nouvelAvenant' | translate }}</h6>
      <div class="row">
        <div class="col-md-4 mb-2">
          <label class="form-label">{{ 'ui.typeDAvenant' | translate }}</label>
          <select class="form-select form-select-sm" formControlName="typeAvenant">
            <option value="PROLONGATION">{{ 'ui.prolongation' | translate }}</option>
            <option value="REVISION_MONTANT">{{ 'ui.revisionDuMontant' | translate }}</option>
            <option value="MODIFICATION_CLAUSES">{{ 'ui.modificationDesClauses' | translate }}</option>
            <option value="RESILIATION_ANTICIPEE">{{ 'ui.resiliationAnticipee' | translate }}</option>
            <option value="SUSPENSION">{{ 'ui.suspension' | translate }}</option>
            <option value="AUTRE">{{ 'ui.autre' | translate }}</option>
          </select>
        </div>
        <div class="col-md-4 mb-2">
          <label class="form-label">{{ 'ui.dateDeSignature2' | translate }}</label>
          <input type="date" class="form-control form-control-sm" formControlName="dateSignature" />
        </div>
        <div class="col-md-4 mb-2">
          <label class="form-label">{{ 'ui.nouvelleEcheance' | translate }}</label>
          <input type="date" class="form-control form-control-sm" formControlName="nouvelleEcheance" />
        </div>
      </div>
      <div class="row">
        <div class="col-md-8 mb-2">
          <label class="form-label">{{ 'ui.objet2' | translate }}</label>
          <input type="text" class="form-control form-control-sm" formControlName="objet" />
        </div>
        <div class="col-md-4 mb-2">
          <label class="form-label">{{ 'ui.montantAdditionnelMru' | translate }}</label>
          <input type="number" class="form-control form-control-sm" formControlName="montantAdditionnel" />
        </div>
      </div>
      @if (form.value.typeAvenant === 'REVISION_MONTANT') {
        <div class="border rounded p-2 mb-2 bg-white">
          <div class="fw-semibold small mb-1">{{ 'ui.avenantNouveauxTarifs' | translate }}</div>
          <div class="small text-muted mb-2">{{ 'ui.avenantNouveauxTarifsAide' | translate }}</div>
          <div class="row g-2">
            @if (!categorie || categorie === 'MENSUEL_CONSOMMATION') {
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.prixUnitaireDeBase' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauPrixUnitaireBase" />
              </div>
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.seuilDUnitesPalier' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauSeuilUnites" />
              </div>
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.prixUnitaireReduitApresPalier' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauPrixUnitaireReduit" />
              </div>
            }
            @if (!categorie || categorie === 'MONTANT_FIXE_MENSUEL') {
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.montantMensuelFixe' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauMontantMensuelBanque" />
              </div>
            }
            @if (!categorie || (categorie === 'ANNUEL' && sousType !== 'BASE_UNITES_ANNUELLES')) {
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.montantAnnuelFixe' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauMontantAnnuelFixe" />
              </div>
            }
            @if (!categorie || (categorie === 'ANNUEL' && sousType === 'BASE_UNITES_ANNUELLES')) {
              <div class="col-md-4">
                <label class="form-label small">{{ 'ui.prixUnitaire' | translate }}</label>
                <input type="number" min="0" class="form-control form-control-sm" formControlName="nouveauPrixUnitaireMinistere" />
              </div>
            }
          </div>
        </div>
      }
      <div class="mb-2">
        <label class="form-label">{{ 'ui.modificationsDesClauses' | translate }}</label>
        <textarea class="form-control form-control-sm" rows="2" formControlName="modificationsClauses"></textarea>
      </div>
      <div class="d-flex gap-2">
        <button type="submit" class="btn btn-sm btn-primary" [disabled]="form.invalid || saving">
          {{ 'ui.enregistrer2' | translate }}
        </button>
        <button type="button" class="btn btn-sm btn-secondary" (click)="cancelled.emit()">{{ 'ui.annuler' | translate }}</button>
      </div>
    </form>
  `,
})
export class AvenantFormComponent {
  @Input() conventionId!: number;
  @Input() categorie: string | null | undefined = null;
  @Input() sousType: string | null | undefined = null;
  @Output() saved = new EventEmitter<IAvenant>();
  @Output() cancelled = new EventEmitter<void>();

  saving = false;

  form = this.fb.group({
    typeAvenant: ['PROLONGATION', Validators.required],
    dateSignature: ['', Validators.required],
    objet: ['', [Validators.required, Validators.maxLength(500)]],
    nouvelleEcheance: [''],
    montantAdditionnel: [null as number | null],
    modificationsClauses: [''],
    nouveauPrixUnitaireBase: [null as number | null, Validators.min(0)],
    nouveauSeuilUnites: [null as number | null, Validators.min(0)],
    nouveauPrixUnitaireReduit: [null as number | null, Validators.min(0)],
    nouveauMontantMensuelBanque: [null as number | null, Validators.min(0)],
    nouveauMontantAnnuelFixe: [null as number | null, Validators.min(0)],
    nouveauPrixUnitaireMinistere: [null as number | null, Validators.min(0)],
  });

  constructor(
    private fb: FormBuilder,
    private avenantService: AvenantService,
  ) {}

  save(): void {
    if (this.form.invalid) return;
    this.saving = true;
    const val = this.form.getRawValue();
    this.avenantService
      .create({
        id: null,
        typeAvenant: val.typeAvenant as any,
        dateSignature: val.dateSignature ? (val.dateSignature as any) : null,
        objet: val.objet,
        nouvelleEcheance: val.nouvelleEcheance ? (val.nouvelleEcheance as any) : null,
        montantAdditionnel: val.montantAdditionnel,
        modificationsClauses: val.modificationsClauses,
        ...(val.typeAvenant === 'REVISION_MONTANT'
          ? {
              nouveauPrixUnitaireBase: val.nouveauPrixUnitaireBase,
              nouveauSeuilUnites: val.nouveauSeuilUnites,
              nouveauPrixUnitaireReduit: val.nouveauPrixUnitaireReduit,
              nouveauMontantMensuelBanque: val.nouveauMontantMensuelBanque,
              nouveauMontantAnnuelFixe: val.nouveauMontantAnnuelFixe,
              nouveauPrixUnitaireMinistere: val.nouveauPrixUnitaireMinistere,
            }
          : {}),
        statut: 'BROUILLON',
        convention: { id: this.conventionId, numConvention: this.conventionId },
      })
      .subscribe({
        next: avenant => {
          this.saved.emit(avenant);
          this.saving = false;
        },
        error: () => {
          this.saving = false;
        },
      });
  }
}
