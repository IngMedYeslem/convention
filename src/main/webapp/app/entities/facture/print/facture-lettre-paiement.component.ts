import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { forkJoin } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { DecimalPipe } from '@angular/common';
import { TranslateModule, TranslateService } from '@ngx-translate/core';
import { dateLongue, montantEnLettres } from 'app/shared/util/montant-en-lettres';

import { IFacture } from '../facture.model';
import { AGENCE, ParametreAgence, ParametreAgenceService } from './agence-info';
import { IClient } from 'app/entities/client/client.model';
import { IConvention } from 'app/entities/convention/convention.model';

@Component({
  selector: 'jhi-facture-lettre-paiement',
  templateUrl: './facture-lettre-paiement.component.html',
  imports: [DecimalPipe, TranslateModule],
})
export class FactureLettreComponent implements OnInit {
  facture: IFacture | null = null;
  client: IClient | null = null;
  convention: IConvention | null = null;
  agence: ParametreAgence = AGENCE;
  loading = true;
  today = new Date();

  private route = inject(ActivatedRoute);
  private parametresAgence = inject(ParametreAgenceService);
  private http = inject(HttpClient);
  private translate = inject(TranslateService);

  ngOnInit(): void {
    this.parametresAgence.lire().subscribe(p => (this.agence = { ...AGENCE, ...p }));
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;

    this.http
      .get<IFacture>(`/api/factures/${id}`)
      .pipe(
        switchMap(facture => {
          this.facture = facture;
          const calls: Record<string, any> = {};
          if (facture.client?.id) {
            calls['client'] = this.http.get<IClient>(`/api/clients/${facture.client.id}`);
          }
          if (facture.convention?.id) {
            calls['convention'] = this.http.get<IConvention>(`/api/conventions/${facture.convention.id}`);
          }
          return forkJoin(Object.keys(calls).length ? calls : { _: this.http.get('/api/account') });
        }),
      )
      .subscribe({
        next: (data: any) => {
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

  get montant(): number {
    return Number(this.facture?.montantTTC ?? this.facture?.montantTotal ?? 0);
  }

  get montantLettres(): string {
    return montantEnLettres(this.montant, this.translate.currentLang);
  }

  fmtDate(d: any): string {
    if (!d) return '—';
    return typeof d.format === 'function' ? d.format('DD/MM/YYYY') : new Date(d).toLocaleDateString('fr-FR');
  }

  fmtDateLong(d: any): string {
    return dateLongue(d, this.translate.currentLang);
  }

  goBack(): void {
    window.history.back();
  }
}
