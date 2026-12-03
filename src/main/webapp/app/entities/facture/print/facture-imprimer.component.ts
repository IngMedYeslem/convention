import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { forkJoin, of } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { DecimalPipe } from '@angular/common';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { dateLongue, montantEnLettres } from 'app/shared/util/montant-en-lettres';

import { IFacture } from '../facture.model';
import { AGENCE, ParametreAgence, ParametreAgenceService } from './agence-info';
import { IClient } from 'app/entities/client/client.model';
import { IConvention } from 'app/entities/convention/convention.model';
import { IDetailFacture } from 'app/entities/detail-facture/detail-facture.model';
import { IFactureGlobale } from '../globale/facture-globale.model';
import dayjs from 'dayjs/esm';

@Component({
  selector: 'jhi-facture-imprimer',
  templateUrl: './facture-imprimer.component.html',
  imports: [DecimalPipe, TranslateModule],
})
export class FactureImprimerComponent implements OnInit {
  facture: IFacture | null = null;
  client: IClient | null = null;
  convention: IConvention | null = null;
  lignes: IDetailFacture[] = [];
  agence: ParametreAgence = AGENCE;
  loading = true;
  today = new Date();
  /** Facture globale (récapitulative) : chaque ligne est une facture regroupée. */
  globale: IFactureGlobale | null = null;
  titreCle = 'print.facture.title';

  private route = inject(ActivatedRoute);
  private parametresAgence = inject(ParametreAgenceService);
  private http = inject(HttpClient);
  private translate = inject(TranslateService);

  ngOnInit(): void {
    this.parametresAgence.lire().subscribe(p => (this.agence = { ...AGENCE, ...p }));
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    if (this.route.snapshot.data['globale']) {
      this.chargerGlobale(id);
      return;
    }

    this.http
      .get<IFacture>(`/api/factures/${id}`)
      .pipe(
        switchMap(facture => {
          this.facture = facture;
          const calls: Record<string, any> = {
            lignes: this.http.get<IDetailFacture[]>(`/api/detail-factures/by-facture/${id}`),
          };
          if (facture.client?.id) {
            calls['client'] = this.http.get<IClient>(`/api/clients/${facture.client.id}`);
          }
          if (facture.convention?.id) {
            calls['convention'] = this.http.get<IConvention>(`/api/conventions/${facture.convention.id}`);
          }
          return forkJoin(calls);
        }),
      )
      .subscribe({
        next: (data: any) => {
          this.lignes = data['lignes'] ?? [];
          this.client = data['client'] ?? null;
          this.convention = data['convention'] ?? null;
          this.loading = false;
          setTimeout(() => window.print(), 400);
        },
        error: () => {
          this.loading = false;
        },
      });
  }

  /** Facture globale : en-tête = la facture globale, lignes = les factures regroupées. */
  private chargerGlobale(id: string): void {
    this.titreCle = 'print.factureGlobale.title';
    this.http
      .get<IFactureGlobale>(`/api/factures-globales/${id}`)
      .pipe(
        switchMap(g => {
          this.globale = g;
          this.facture = {
            id: g.id,
            ancienneRef: g.reference,
            dateFacture: dayjs(g.dateFacture),
            observations: g.observations,
            montantTotal: g.montantHT,
            montantTTC: g.montantTTC,
          } as IFacture;
          this.lignes = g.factures.map(
            (l, i) =>
              ({
                id: i + 1,
                designation: l.libelle ?? '',
                prixUnitaire: l.montantHT,
                quantite: 1,
                montantHT: l.montantHT,
                tauxTVA: l.montantHT ? Math.round((l.montantTVA / l.montantHT) * 100) : 0,
                montantTVA: l.montantTVA,
                montantTTC: l.montantTTC,
              }) as IDetailFacture,
          );
          const calls: Record<string, any> = {};
          calls['client'] = g.clientId ? this.http.get<IClient>(`/api/clients/${g.clientId}`) : of(null);
          calls['convention'] = g.conventionId ? this.http.get<IConvention>(`/api/conventions/${g.conventionId}`) : of(null);
          return forkJoin(calls);
        }),
      )
      .subscribe({
        next: (data: any) => {
          this.client = data['client'] ?? null;
          this.convention = data['convention'] ?? null;
          this.loading = false;
          setTimeout(() => window.print(), 400);
        },
        error: () => (this.loading = false),
      });
  }

  /** Paramètres du libellé d'une ligne de facture globale (traduit dans le gabarit, donc dans la langue active). */
  ligneGlobale(i: number): Record<string, string> {
    const l = this.globale?.factures[i];
    // Isolats de direction (LRI … PDI) : « 2026/CV/001 » et les dates restent lisibles dans une phrase arabe.
    const ltr = (v: string): string => `\u2066${v}\u2069`;
    return {
      ref: ltr(l?.reference ?? ''),
      date: ltr(l?.dateFacture ? dayjs(l.dateFacture).format('DD/MM/YYYY') : '—'),
      libelle: l?.libelle ?? '',
    };
  }

  get totalHT(): number {
    return this.lignes.reduce((s, l) => s + Number(l.montantHT ?? 0), 0);
  }
  get totalTVA(): number {
    return this.lignes.reduce((s, l) => s + Number(l.montantTVA ?? 0), 0);
  }
  get totalTTC(): number {
    return this.lignes.reduce((s, l) => s + Number(l.montantTTC ?? 0), 0);
  }

  get montantNetEnLettres(): string {
    const montant = this.totalTTC > 0 ? this.totalTTC : Number(this.facture?.montantTTC ?? this.facture?.montantTotal ?? 0);
    return montantEnLettres(montant, this.translate.currentLang);
  }

  fmtDate(d: any): string {
    if (!d) return '—';
    return typeof d.format === 'function' ? d.format('DD/MM/YYYY') : new Date(d).toLocaleDateString('fr-FR');
  }

  goBack(): void {
    window.history.back();
  }
}
