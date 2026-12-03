import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import SharedModule from 'app/shared/shared.module';

interface LigneJournal {
  id: number;
  dateAction: string;
  utilisateur: string;
  niveau: string | null;
  objet: string;
  objetId: number | null;
  reference: string | null;
  action: string;
  details: string | null;
}

/** Journal d'audit : qui a fait quoi, quand, sur quel objet (lecture seule). */
@Component({
  selector: 'jhi-journal-audit',
  imports: [SharedModule, FormsModule],
  template: `
    <div class="container-fluid py-3">
      <h2 class="mb-1"><fa-icon icon="list" class="me-2 text-primary"></fa-icon>{{ 'journal.titre' | translate }}</h2>
      <p class="text-muted small mb-3">{{ 'journal.description' | translate }}</p>
      <jhi-alert-error />
      <div class="row g-2 align-items-end mb-3">
        <div class="col-md-3">
          <label class="form-label small" for="j-objet">{{ 'journal.objet' | translate }}</label>
          <select id="j-objet" class="form-select form-select-sm" [(ngModel)]="objet" (change)="charger(0)">
            <option value="">{{ 'journal.tous' | translate }}</option>
            @for (o of objets; track o) {
              <option [value]="o">{{ 'journal.objets.' + o | translate }}</option>
            }
          </select>
        </div>
        <div class="col-md-3">
          <label class="form-label small" for="j-user">{{ 'journal.utilisateur' | translate }}</label>
          <input id="j-user" class="form-control form-control-sm" [(ngModel)]="utilisateur" (keyup.enter)="charger(0)" dir="ltr" />
        </div>
        <div class="col-md-2">
          <button type="button" class="btn btn-primary btn-sm" (click)="charger(0)">
            <fa-icon icon="search"></fa-icon> {{ 'ui.afficher' | translate }}
          </button>
        </div>
      </div>
      <div class="table-responsive">
        <table class="table table-sm table-bordered align-middle small" style="table-layout: fixed; width: 100%">
          <thead class="table-light">
            <tr>
              <th style="width: 10rem">{{ 'journal.date' | translate }}</th>
              <th style="width: 12rem">{{ 'journal.utilisateur' | translate }}</th>
              <th style="width: 7rem">{{ 'journal.objet' | translate }}</th>
              <th style="width: 9rem">{{ 'journal.reference' | translate }}</th>
              <th style="width: 9rem">{{ 'journal.action' | translate }}</th>
              <th>{{ 'journal.details' | translate }}</th>
            </tr>
          </thead>
          <tbody>
            @for (l of lignes(); track l.id) {
              <tr>
                <td dir="ltr" class="text-nowrap">{{ l.dateAction | date: 'dd/MM/yyyy HH:mm:ss' }}</td>
                <td class="text-break">
                  <span dir="ltr">{{ l.utilisateur }}</span>
                  @if (l.niveau) {
                    <span class="text-muted">({{ 'historiqueStatut.niveaux.' + l.niveau | translate }})</span>
                  }
                </td>
                <td>{{ 'journal.objets.' + l.objet | translate }}</td>
                <td dir="ltr" class="text-break">{{ l.reference }}</td>
                <td>
                  <span class="badge bg-secondary">{{ 'journal.actions.' + l.action | translate }}</span>
                </td>
                <td class="text-break" dir="auto" style="white-space: normal; overflow-wrap: anywhere">{{ l.details }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="6" class="text-center text-muted py-3">{{ 'journal.vide' | translate }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <div class="d-flex gap-2 justify-content-center">
        <button type="button" class="btn btn-outline-secondary btn-sm" [disabled]="page === 0" (click)="charger(page - 1)">‹</button>
        <span class="small align-self-center">{{ page + 1 }} / {{ pages() || 1 }}</span>
        <button type="button" class="btn btn-outline-secondary btn-sm" [disabled]="page + 1 >= pages()" (click)="charger(page + 1)">
          ›
        </button>
      </div>
    </div>
  `,
})
export default class JournalAuditComponent implements OnInit {
  readonly objets = ['FACTURE', 'PAIEMENT', 'PARTENAIRE', 'AVENANT', 'PARAMETRES_AGENCE', 'UTILISATEUR', 'CONNEXION'];
  objet = '';
  utilisateur = '';
  page = 0;
  lignes = signal<LigneJournal[]>([]);
  pages = signal(0);
  private readonly http = inject(HttpClient);

  ngOnInit(): void {
    this.charger(0);
  }

  charger(page: number): void {
    this.page = page;
    let params = new HttpParams().set('page', page).set('size', 50);
    if (this.objet) params = params.set('objet', this.objet);
    if (this.utilisateur.trim()) params = params.set('utilisateur', this.utilisateur.trim().toLowerCase());
    this.http.get<LigneJournal[]>('/api/journal-audit', { params, observe: 'response' }).subscribe(res => {
      this.lignes.set(res.body ?? []);
      const total = Number(res.headers.get('X-Total-Count') ?? 0);
      this.pages.set(Math.ceil(total / 50));
    });
  }
}
