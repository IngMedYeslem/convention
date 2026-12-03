import { translateServerError } from 'app/core/util/server-error';
import { Component, OnInit, computed, effect, inject, input, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import SharedModule from 'app/shared/shared.module';

export type StatutPrevue = 'OK' | 'MANQUANTE' | 'ECART' | 'A_VENIR' | 'NON_PREVUE' | 'EXCLUE';

export interface FacturePrevue {
  conventionId: number;
  numConvention: number;
  clientId: number | null;
  nomClient: string;
  categorie: string | null;
  typeFacture: string;
  datePrevue: string | null;
  montantPrevu: number | null;
  description: string;
  factureCreee: boolean;
  factureReelleId: number | null;
  nombreFactures: number;
  unites: number | null;
  montantReel: number | null;
  ecart: number | null;
  statut: StatutPrevue;
  unitesRequises: boolean;
}

export interface ClientMonitoring {
  clientId: number;
  nomClient: string;
  categorie: string | null;
  nombreConventions: number;
  nombrePrevues: number;
  nombreCreees: number;
  nombreManquantes: number;
  nombreEcarts: number;
  montantPrevu: number;
  montantFacture: number;
  ecart: number;
}

type Filtre = 'TOUT' | 'A_TRAITER' | 'MANQUANTE' | 'ECART' | 'OK';

const API = '/api/facture-monitoring';
const GEN = '/api/facture-generation';

/**
 * Contrôle de la facturation : factures qui devraient exister (selon la convention) face aux factures émises.
 * Utilisable en page autonome (vue par client) ou intégré à une convention via l'entrée `conventionId`.
 */
@Component({
  selector: 'jhi-facture-monitoring',
  imports: [SharedModule, RouterModule, FormsModule],
  styleUrl: './facture-monitoring.component.scss',
  templateUrl: './facture-monitoring.component.html',
})
export class FactureMonitoringComponent implements OnInit {
  readonly conventionId = input<number | null | undefined>(null);
  readonly embedded = input(false);

  readonly clients = signal<ClientMonitoring[]>([]);
  readonly selectedClientId = signal<number | null>(null);
  readonly prevues = signal<FacturePrevue[]>([]);
  readonly loading = signal(false);
  readonly busyKey = signal<string | null>(null);
  readonly message = signal<{ type: 'success' | 'danger'; text: string } | null>(null);
  readonly filtre = signal<Filtre>('A_TRAITER');
  readonly unitesSaisies: Partial<Record<string, number | null>> = {};

  readonly selectedClient = computed(() => this.clients().find(c => c.clientId === this.selectedClientId()) ?? null);

  readonly compteurs = computed(() => {
    const list = this.prevues().filter(p => p.statut !== 'A_VENIR' && p.statut !== 'EXCLUE');
    return {
      total: list.filter(p => p.statut !== 'NON_PREVUE').length,
      ok: list.filter(p => p.statut === 'OK').length,
      manquantes: list.filter(p => p.statut === 'MANQUANTE').length,
      ecarts: list.filter(p => p.statut === 'ECART' || p.statut === 'NON_PREVUE').length,
      montantPrevu: list.reduce((s, p) => s + (p.montantPrevu ?? 0), 0),
      montantFacture: list.reduce((s, p) => s + (p.montantReel ?? 0), 0),
    };
  });

  readonly lignes = computed(() => {
    const list = this.prevues();
    switch (this.filtre()) {
      case 'A_TRAITER':
        return list.filter(p => p.statut === 'MANQUANTE' || p.statut === 'ECART' || p.statut === 'NON_PREVUE');
      case 'MANQUANTE':
        return list.filter(p => p.statut === 'MANQUANTE');
      case 'ECART':
        return list.filter(p => p.statut === 'ECART' || p.statut === 'NON_PREVUE');
      case 'OK':
        return list.filter(p => p.statut === 'OK');
      default:
        return list;
    }
  });

  private readonly http = inject(HttpClient);
  private readonly translate = inject(TranslateService);

  constructor() {
    effect(() => {
      if (this.conventionId()) {
        this.loadPrevues();
      }
    });
  }

  ngOnInit(): void {
    if (!this.conventionId()) {
      this.loadClients();
    }
  }

  loadClients(): void {
    this.http.get<ClientMonitoring[]>(`${API}/clients`).subscribe(data => {
      this.clients.set(data);
      if (this.selectedClientId() === null && data.length > 0) {
        const prioritaire = data.find(c => c.nombreManquantes + c.nombreEcarts > 0) ?? data[0];
        this.selectClient(prioritaire.clientId);
      }
    });
  }

  selectClient(clientId: number): void {
    this.selectedClientId.set(clientId);
    this.loadPrevues();
  }

  refresh(): void {
    this.message.set(null);
    if (this.conventionId()) {
      this.loadPrevues();
    } else {
      this.loadClients();
      this.loadPrevues();
    }
  }

  loadPrevues(): void {
    const convId = this.conventionId();
    const clientId = this.selectedClientId();
    const url = convId ? `${API}/convention/${convId}` : clientId ? `${API}/client/${clientId}` : null;
    if (!url) {
      return;
    }
    this.loading.set(true);
    this.http.get<FacturePrevue[]>(url).subscribe({
      next: data => {
        this.prevues.set(data);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  key(p: FacturePrevue): string {
    return `${p.conventionId}_${p.typeFacture}_${p.datePrevue ?? ''}_${p.factureReelleId ?? ''}`;
  }

  peutGenerer(p: FacturePrevue): boolean {
    return p.statut === 'MANQUANTE';
  }

  generer(p: FacturePrevue): void {
    const k = this.key(p);
    let url: string;
    let body: unknown = {};
    if (p.typeFacture === 'ACOMPTE_SIGNATURE') {
      url = `${GEN}/convention/${p.conventionId}/signature`;
    } else if (p.typeFacture === 'SOLDE_LIVRAISON') {
      url = `${GEN}/convention/${p.conventionId}/livraison`;
    } else {
      const unites = this.unitesSaisies[k];
      if (p.unitesRequises && (unites === null || unites === undefined || unites < 0)) {
        this.message.set({ type: 'danger', text: this.translate.instant('monitoring.unitesObligatoires') });
        return;
      }
      url = `${GEN}/convention/${p.conventionId}/periode`;
      body = { periode: p.datePrevue, unites: p.unitesRequises ? unites : null };
    }
    this.busyKey.set(k);
    this.http.post<{ numFacture: number; ancienneRef?: string | null; montantTotal: number }>(url, body).subscribe({
      next: f => {
        this.busyKey.set(null);
        this.message.set({
          type: 'success',
          text: this.translate.instant('monitoring.factureGeneree', { num: f.ancienneRef ?? f.numFacture }),
        });
        this.refresh();
      },
      error: (err: HttpErrorResponse) => {
        this.busyKey.set(null);
        this.message.set({ type: 'danger', text: this.erreur(err) });
      },
    });
  }

  genererTout(): void {
    this.busyKey.set('ALL');
    this.http.post<unknown[]>(`${GEN}/active-conventions`, {}).subscribe({
      next: list => {
        this.busyKey.set(null);
        this.message.set({ type: 'success', text: this.translate.instant('monitoring.generees', { count: list.length }) });
        this.refresh();
      },
      error: (err: HttpErrorResponse) => {
        this.busyKey.set(null);
        this.message.set({ type: 'danger', text: this.erreur(err) });
      },
    });
  }

  taux(c: ClientMonitoring): number {
    return c.nombrePrevues ? Math.round((100 * Math.min(c.nombreCreees, c.nombrePrevues)) / c.nombrePrevues) : 100;
  }

  private erreur(err: HttpErrorResponse): string {
    return translateServerError(this.translate, err, 'monitoring.erreurGeneration');
  }
}
