import { AccountService } from 'app/core/auth/account.service';
import { TranslateService, TranslateModule } from '@ngx-translate/core';
import { Component, Input, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { translateServerError } from 'app/core/util/server-error';
import { IAvenant } from './avenant.model';
import { AvenantService } from './avenant.service';
import { AvenantFormComponent } from './avenant-form.component';

@Component({
  selector: 'jhi-avenant-list',
  standalone: true,
  imports: [CommonModule, RouterModule, AvenantFormComponent, TranslateModule],
  template: `
    <div class="card mt-3">
      <div class="card-header d-flex justify-content-between align-items-center">
        <h6 class="mb-0">{{ 'ui.avenants' | translate }}{{ avenants.length }})</h6>
        <button class="btn btn-sm btn-primary" (click)="showForm = !showForm" [hidden]="!compte.estService()">
          <span>{{ 'ui.nouvelAvenant2' | translate }}</span>
        </button>
      </div>
      <div class="card-body p-0">
        @if (showForm) {
          <div class="p-3 border-bottom bg-light">
            <jhi-avenant-form
              [conventionId]="conventionId"
              [categorie]="categorie"
              [sousType]="sousType"
              (saved)="onSaved($event)"
              (cancelled)="showForm = false"
            />
          </div>
        }
        @if (erreur) {
          <div class="alert alert-danger py-2 m-2 small">{{ erreur }}</div>
        }
        @if (avenants.length === 0) {
          <p class="text-muted p-3 mb-0">{{ 'ui.aucunAvenantEnregistre' | translate }}</p>
        }
        <table class="table table-sm table-hover mb-0">
          @if (avenants.length > 0) {
            <thead class="table-light">
              <tr>
                <th>N°</th>
                <th>{{ 'ui.dateSignature' | translate }}</th>
                <th>{{ 'ui.type' | translate }}</th>
                <th>{{ 'ui.objet' | translate }}</th>
                <th>{{ 'ui.nouvelleEcheance' | translate }}</th>
                <th>{{ 'ui.statut' | translate }}</th>
                <th>{{ 'ui.actions' | translate }}</th>
              </tr>
            </thead>
            <tbody>
              @for (av of avenants; track av.id) {
                <tr>
                  <td>{{ av.numeroAvenant }}</td>
                  <td>{{ $any(av.dateSignature) | date: 'dd/MM/yyyy' }}</td>
                  <td>
                    <span class="badge bg-info">{{ 'enums.TypeAvenant.' + av.typeAvenant | translate }}</span>
                  </td>
                  <td>
                    {{ av.objet }}
                    @if (tarifs(av); as t) {
                      <div class="small text-success" dir="auto">{{ 'ui.avenantNouveauxTarifsCourt' | translate }} : {{ t }}</div>
                    }
                  </td>
                  <td>{{ $any(av.nouvelleEcheance) | date: 'dd/MM/yyyy' }}</td>
                  <td>
                    <span [class]="getStatutClass(av.statut)">{{ 'enums.StatutAvenant.' + av.statut | translate }}</span>
                  </td>
                  <td>
                    @if (av.statut === 'BROUILLON' || av.statut === 'EN_VALIDATION') {
                      <button class="btn btn-xs btn-success me-1" (click)="signer(av.id)" [hidden]="!compte.estDirection()">
                        {{ 'ui.signer' | translate }}
                      </button>
                    }
                    @if (av.statut === 'BROUILLON') {
                      <button class="btn btn-xs btn-danger" (click)="supprimer(av.id)" [hidden]="!compte.estService()">
                        {{ 'ui.suppr' | translate }}
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          }
        </table>
      </div>
    </div>
  `,
})
export class AvenantListComponent implements OnInit {
  protected readonly compte = inject(AccountService);
  @Input() conventionId!: number;
  @Input() categorie: string | null | undefined = null;
  @Input() sousType: string | null | undefined = null;
  erreur: string | null = null;
  avenants: IAvenant[] = [];
  showForm = false;

  private readonly translateSvc = inject(TranslateService);

  constructor(private avenantService: AvenantService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.avenantService.findByConvention(this.conventionId).subscribe(data => (this.avenants = data));
  }

  onSaved(avenant: IAvenant): void {
    this.avenants = [...this.avenants, avenant];
    this.showForm = false;
  }

  signer(id: number): void {
    this.erreur = null;
    this.avenantService.signer(id).subscribe({
      next: () => this.load(),
      error: (err: HttpErrorResponse) => (this.erreur = translateServerError(this.translateSvc, err, 'error.http.400')),
    });
  }

  supprimer(id: number): void {
    if (confirm(this.translateSvc.instant('messages.confirmSupprAvenant') as string)) {
      this.avenantService.delete(id).subscribe(() => this.load());
    }
  }

  /** Résumé des nouveaux tarifs d'un avenant de révision (vide si aucun). */
  tarifs(av: IAvenant): string {
    const t = this.translateSvc;
    const parts: string[] = [];
    const add = (cle: string, v: number | null | undefined): void => {
      if (v !== null && v !== undefined) {
        parts.push(`${t.instant(cle) as string} ${v}`);
      }
    };
    add('ui.prixUnitaireDeBase', av.nouveauPrixUnitaireBase);
    add('ui.seuilDUnitesPalier', av.nouveauSeuilUnites);
    add('ui.prixUnitaireReduitApresPalier', av.nouveauPrixUnitaireReduit);
    add('ui.montantMensuelFixe', av.nouveauMontantMensuelBanque);
    add('ui.montantAnnuelFixe', av.nouveauMontantAnnuelFixe);
    add('ui.prixUnitaire', av.nouveauPrixUnitaireMinistere);
    return parts.join(' · ');
  }

  getStatutClass(statut: string | null | undefined): string {
    switch (statut) {
      case 'SIGNE':
        return 'badge bg-success';
      case 'EN_VALIDATION':
        return 'badge bg-warning text-dark';
      case 'ANNULE':
        return 'badge bg-danger';
      default:
        return 'badge bg-secondary';
    }
  }
}
