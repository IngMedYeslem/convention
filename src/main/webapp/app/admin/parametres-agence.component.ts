import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { TranslateService } from '@ngx-translate/core';
import SharedModule from 'app/shared/shared.module';
import { AccountService } from 'app/core/auth/account.service';
import { translateServerError } from 'app/core/util/server-error';
import { AGENCE, ParametreAgence, ParametreAgenceService } from 'app/entities/facture/print/agence-info';

/** Données officielles de l'Agence imprimées sur les factures : modifiables par la Direction ou l'administrateur. */
@Component({
  selector: 'jhi-parametres-agence',
  imports: [SharedModule, FormsModule],
  template: `
    <div class="container py-3" style="max-width: 760px">
      <h4 class="page-title mb-1"><fa-icon icon="cogs" class="text-primary me-2"></fa-icon>{{ 'parametresAgence.titre' | translate }}</h4>
      <p class="text-muted small">{{ 'parametresAgence.aide' | translate }}</p>

      @if (p().provisoire) {
        <div class="alert alert-warning py-2 small">{{ 'parametresAgence.provisoire' | translate }}</div>
      }
      @if (message(); as m) {
        <div class="alert py-2 small" [class.alert-success]="m.ok" [class.alert-danger]="!m.ok">{{ m.texte }}</div>
      }

      <form class="gov-card p-3" (ngSubmit)="enregistrer()">
        <div class="row g-3">
          @for (c of champs; track c.cle) {
            <div [class]="c.large ? 'col-12' : 'col-md-6'">
              <label class="form-label" [for]="c.cle">{{ 'parametresAgence.champ.' + c.cle | translate }}</label>
              <input
                class="form-control"
                [id]="c.cle"
                [name]="c.cle"
                [attr.dir]="c.ltr ? 'ltr' : null"
                maxlength="255"
                [disabled]="!peutModifier()"
                [(ngModel)]="formulaire[c.cle]"
              />
            </div>
          }
        </div>
        @if (p().dateModification) {
          <div class="small text-muted mt-3">
            {{
              'parametresAgence.derniereModif'
                | translate: { date: (p().dateModification | date: 'dd/MM/yyyy HH:mm'), par: p().modifiePar ?? '—' }
            }}
          </div>
        }
        <div class="mt-3">
          @if (peutModifier()) {
            <button type="submit" class="btn btn-primary" [disabled]="enCours()">
              <fa-icon icon="save" class="me-1"></fa-icon>{{ 'entity.action.save' | translate }}
            </button>
          } @else {
            <span class="small text-muted">{{ 'parametresAgence.lectureSeule' | translate }}</span>
          }
        </div>
      </form>
    </div>
  `,
})
export default class ParametresAgenceComponent implements OnInit {
  readonly champs: { cle: keyof ParametreAgence & string; ltr?: boolean; large?: boolean }[] = [
    { cle: 'adresse', large: true },
    { cle: 'nif', ltr: true },
    { cle: 'telephone', ltr: true },
    { cle: 'email', ltr: true },
    { cle: 'compteTresor', ltr: true },
    { cle: 'compteOperation', ltr: true },
  ];

  readonly p = signal<ParametreAgence>(AGENCE);
  readonly enCours = signal(false);
  readonly message = signal<{ ok: boolean; texte: string } | null>(null);
  formulaire: Record<string, string | null> = {};

  private readonly service = inject(ParametreAgenceService);
  private readonly accountService = inject(AccountService);
  private readonly translate = inject(TranslateService);

  /** La Direction, ou l'administrateur non rattaché à une unité (même règle que le serveur). */
  readonly peutModifier = computed(() => {
    const account = this.accountService.trackCurrentAccount()() as any;
    const niveau = account?.niveauHierarchique as string | undefined;
    return niveau ? niveau === 'DIRECTION' : this.accountService.hasAnyAuthority('ROLE_ADMIN');
  });

  ngOnInit(): void {
    this.service.lire().subscribe(p => this.charger(p));
  }

  enregistrer(): void {
    this.enCours.set(true);
    this.message.set(null);
    const corps = { ...this.p(), ...this.formulaire } as ParametreAgence;
    this.service.modifier(corps).subscribe({
      next: p => {
        this.charger(p);
        this.enCours.set(false);
        this.message.set({ ok: true, texte: this.translate.instant('parametresAgence.enregistre') });
      },
      error: (err: HttpErrorResponse) => {
        this.enCours.set(false);
        this.message.set({ ok: false, texte: translateServerError(this.translate, err, 'error.http.400') });
      },
    });
  }

  private charger(p: ParametreAgence): void {
    this.p.set(p);
    this.formulaire = {};
    for (const c of this.champs) {
      this.formulaire[c.cle] = (p[c.cle] as string | null) ?? '';
    }
  }
}
