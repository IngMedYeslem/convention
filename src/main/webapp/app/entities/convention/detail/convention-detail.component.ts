import { Component, OnInit, inject, input, effect } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterModule } from '@angular/router';

import SharedModule from 'app/shared/shared.module';
import { FormatMediumDatePipe } from 'app/shared/date';
import { IConvention } from '../convention.model';
import { IFacture } from 'app/entities/facture/facture.model';
import { IDetailConvention } from 'app/entities/detail-convention/detail-convention.model';
import { AccountService } from 'app/core/auth/account.service';

import { FactureMonitoringComponent } from 'app/entities/facture/monitoring/facture-monitoring.component';
import { AvenantListComponent } from 'app/entities/avenant/avenant-list.component';
import { FacturesGlobalesComponent } from 'app/entities/facture/globale/factures-globales.component';

@Component({
  selector: 'jhi-convention-detail',
  templateUrl: './convention-detail.component.html',
  imports: [SharedModule, RouterModule, FormatMediumDatePipe, FactureMonitoringComponent, AvenantListComponent, FacturesGlobalesComponent],
})
export class ConventionDetailComponent implements OnInit {
  convention = input<IConvention | null>(null);

  factures: IFacture[] = [];
  suspensions: {
    id: number;
    cause: 'CLIENT' | 'AGENCE';
    motif: string;
    dateDebut: string;
    dateFin: string | null;
    suspenduPar: string | null;
    reactivePar: string | null;
  }[] = [];
  historique: {
    id: number;
    action: string;
    ancienStatut: string | null;
    nouveauStatut: string;
    utilisateur: string;
    niveau: string | null;
    dateAction: string;
    commentaire: string | null;
  }[] = [];
  detailConventions: IDetailConvention[] = [];
  payeParFacture: Record<number, number> = {};

  protected http = inject(HttpClient);
  private accountService = inject(AccountService);
  readonly currentAccount = inject(AccountService).trackCurrentAccount();

  get canEdit(): boolean {
    const account = this.currentAccount();
    if (!account) return false;
    const conv = this.convention();
    if (!conv) return false;
    // SERVICE: can only edit conventions created by their own unit
    if (account.niveauHierarchique === 'SERVICE') {
      return conv.createdByUniteId === account.uniteOrgId;
    }
    // DEPARTEMENT and DIRECTION: read-only (approval workflow, not direct edit)
    return false;
  }

  constructor() {
    effect(() => {
      const conv = this.convention();
      if (conv?.id) {
        this.loadRelatedData(conv.id);
      }
    });
  }

  ngOnInit(): void {}

  get totalDetailConvention(): number {
    return this.detailConventions.reduce((s, d) => s + Number(d.montantTotal ?? 0), 0);
  }

  get totalFactures(): number {
    return this.factures.reduce((s, f) => s + Number(f.montantTotal ?? 0), 0);
  }

  /** Total TTC des factures non annulées : c'est le montant que le client doit payer. */
  get totalTTC(): number {
    return this.factures.filter(f => f.statut !== 'ANNULEE').reduce((s, f) => s + Number(f.montantTTC ?? f.montantTotal ?? 0), 0);
  }

  /** Somme des paiements réellement enregistrés (paiements partiels compris). */
  get totalPaye(): number {
    return Object.values(this.payeParFacture).reduce((s, v) => s + v, 0);
  }

  get totalImpaye(): number {
    return Math.max(0, this.totalTTC - this.totalPaye);
  }

  statutBadge(statut: string | null | undefined): string {
    switch (statut) {
      case 'PAYEE':
        return 'bg-success';
      case 'EMISE':
        return 'bg-info text-dark';
      case 'IMPAYEE':
        return 'bg-danger';
      case 'ANNULEE':
        return 'bg-secondary';
      case 'BROUILLON':
        return 'bg-warning text-dark';
      default:
        return 'bg-light text-dark border';
    }
  }

  statutLabel(statut: string | null | undefined): string {
    switch (statut) {
      case 'PAYEE':
        return 'Payée';
      case 'EMISE':
        return 'Émise';
      case 'IMPAYEE':
        return 'Impayée';
      case 'ANNULEE':
        return 'Annulée';
      case 'BROUILLON':
        return 'Brouillon';
      default:
        return statut ?? '—';
    }
  }

  previousState(): void {
    window.history.back();
  }

  /** Après un règlement groupé : recharger factures et paiements. */
  rechargerFactures(conventionId: number): void {
    this.loadRelatedData(conventionId);
  }

  private loadRelatedData(conventionId: number): void {
    this.http
      .get<IDetailConvention[]>(`/api/detail-conventions/by-convention/${conventionId}`)
      .subscribe(details => (this.detailConventions = details));

    this.http.get<IFacture[]>(`/api/factures?conventionId.equals=${conventionId}&size=200&sort=dateFacture,asc`).subscribe(factures => {
      this.factures = factures;
      this.payeParFacture = {};
      for (const f of factures) {
        this.http.get<{ montant?: number | null }[]>(`/api/payments/by-facture/${f.id}`).subscribe(ps => {
          this.payeParFacture = { ...this.payeParFacture, [f.id]: ps.reduce((s, p) => s + Number(p.montant ?? 0), 0) };
        });
      }
    });

    this.http
      .get<ConventionDetailComponent['suspensions']>(`/api/convention-workflow/${conventionId}/suspensions`)
      .subscribe(list => (this.suspensions = list));

    this.http
      .get<ConventionDetailComponent['historique']>(`/api/convention-workflow/${conventionId}/historique`)
      .subscribe(list => (this.historique = list));
  }
}
