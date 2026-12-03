import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import SharedModule from 'app/shared/shared.module';

export type CauseSuspension = 'CLIENT' | 'AGENCE';

export interface SuspensionChoix {
  cause: CauseSuspension;
  motif: string;
  dateDebut: string;
}

/**
 * Demande la cause (qui décide de la facturation des mois suspendus) et le motif avant de suspendre une convention.
 * Ferme la modale avec un {@link SuspensionChoix}, ou la rejette si l'utilisateur annule.
 */
@Component({
  selector: 'jhi-suspension-dialog',
  imports: [SharedModule, FormsModule],
  templateUrl: './suspension-dialog.component.html',
})
export class SuspensionDialogComponent {
  numConvention: number | null | undefined = null;
  cause: CauseSuspension | null = null;
  motif = '';
  /** Date d'effet : aujourd'hui par défaut ; une date antérieure est permise (décision de la Direction). */
  readonly aujourdhui = new Date().toISOString().slice(0, 10);
  dateDebut = this.aujourdhui;

  readonly activeModal = inject(NgbActiveModal);

  get valide(): boolean {
    return this.cause !== null && this.motif.trim().length > 0 && !!this.dateDebut && this.dateDebut <= this.aujourdhui;
  }

  confirmer(): void {
    if (this.valide && this.cause) {
      this.activeModal.close({ cause: this.cause, motif: this.motif.trim(), dateDebut: this.dateDebut } satisfies SuspensionChoix);
    }
  }
}
