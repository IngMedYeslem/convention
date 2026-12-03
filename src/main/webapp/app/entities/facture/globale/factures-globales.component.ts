import { Component, EventEmitter, Input, OnChanges, Output, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import dayjs from 'dayjs/esm';
import { TranslateService } from '@ngx-translate/core';

import SharedModule from 'app/shared/shared.module';
import { FormatMediumDatePipe } from 'app/shared/date';
import { IFacture } from 'app/entities/facture/facture.model';
import { IFactureGlobale } from './facture-globale.model';

const API = '/api/factures-globales';

/**
 * Factures globales (récapitulatives) d'une convention : regrouper plusieurs factures émises en un seul document
 * pour le client (ex. un trimestre, une année), le régler en une fois, l'imprimer ou l'annuler.
 */
@Component({
  selector: 'jhi-factures-globales',
  templateUrl: './factures-globales.component.html',
  imports: [SharedModule, FormsModule, RouterModule, FormatMediumDatePipe],
})
export class FacturesGlobalesComponent implements OnChanges {
  @Input({ required: true }) conventionId!: number;
  /** Toutes les factures de la convention (pour la sélection). */
  @Input() factures: IFacture[] = [];
  /** Émis après un règlement : la page parente recharge ses factures et paiements. */
  @Output() readonly modifie = new EventEmitter<void>();

  globales: IFactureGlobale[] = [];
  creation = false;
  selection: Record<number, boolean> = {};
  dateFacture = dayjs().format('YYYY-MM-DD');
  observations = '';

  reglementPour: IFactureGlobale | null = null;
  reglement = { numPaiement: '', datePaiement: dayjs().format('YYYY-MM-DD'), modePaiement: 'VIREMENT', reference: '' };

  busy = false;
  erreur: string | null = null;

  private http = inject(HttpClient);
  private translate = inject(TranslateService);

  ngOnChanges(): void {
    if (this.conventionId) {
      this.charger();
    }
  }

  /** Factures émises (non annulées, hors avoirs) qui ne sont pas déjà dans une facture globale active. */
  get selectionnables(): IFacture[] {
    const prises = new Set(this.globales.filter(g => g.statut !== 'ANNULEE').flatMap(g => g.factures.map(l => l.factureId)));
    return this.factures.filter(f => f.statut !== 'ANNULEE' && f.statut !== 'BROUILLON' && f.typeFacture !== 'AVOIR' && !prises.has(f.id));
  }

  get selectionnees(): IFacture[] {
    return this.selectionnables.filter(f => this.selection[f.id]);
  }

  get totalSelectionTTC(): number {
    return this.selectionnees.reduce((s, f) => s + Number(f.montantTTC ?? f.montantTotal ?? 0), 0);
  }

  toutSelectionner(v: boolean): void {
    this.selection = {};
    if (v) {
      this.selectionnables.forEach(f => (this.selection[f.id] = true));
    }
  }

  ouvrirCreation(): void {
    this.creation = true;
    this.selection = {};
    this.observations = '';
    this.dateFacture = dayjs().format('YYYY-MM-DD');
    this.erreur = null;
  }

  creer(): void {
    this.executer(
      this.http.post<IFactureGlobale>(API, {
        conventionId: this.conventionId,
        factureIds: this.selectionnees.map(f => f.id),
        dateFacture: this.dateFacture,
        observations: this.observations,
      }),
      () => (this.creation = false),
    );
  }

  ouvrirReglement(g: IFactureGlobale): void {
    this.reglementPour = g;
    this.reglement = { numPaiement: '', datePaiement: dayjs().format('YYYY-MM-DD'), modePaiement: 'VIREMENT', reference: '' };
    this.erreur = null;
  }

  regler(): void {
    if (!this.reglementPour) return;
    this.executer(this.http.post<IFactureGlobale>(`${API}/${this.reglementPour.id}/regler`, this.reglement), () => {
      this.reglementPour = null;
      this.modifie.emit();
    });
  }

  annuler(g: IFactureGlobale): void {
    const motif = window.prompt(this.translate.instant('globale.motifInvite'));
    if (!motif?.trim()) return;
    this.executer(this.http.post<IFactureGlobale>(`${API}/${g.id}/annuler`, { motif }), () => undefined);
  }

  private executer(req: ReturnType<HttpClient['post']>, ok: () => void): void {
    this.busy = true;
    this.erreur = null;
    req.subscribe({
      next: () => {
        this.busy = false;
        ok();
        this.charger();
      },
      error: (e: HttpErrorResponse) => {
        this.busy = false;
        const cle: string | undefined = e.error?.message;
        this.erreur = cle?.startsWith('error.') ? this.translate.instant(cle, e.error?.params ?? {}) : (e.error?.detail ?? e.message);
      },
    });
  }

  private charger(): void {
    this.http.get<IFactureGlobale[]>(API, { params: { conventionId: this.conventionId } }).subscribe(l => (this.globales = l));
  }
}
