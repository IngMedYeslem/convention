import { Component, OnInit, inject } from '@angular/core';
import { HttpClient, HttpResponse } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';
import { Observable, forkJoin, of } from 'rxjs';
import { finalize, map, switchMap } from 'rxjs/operators';

import SharedModule from 'app/shared/shared.module';
import { FormsModule, ReactiveFormsModule } from '@angular/forms';

import { AlertError } from 'app/shared/alert/alert-error.model';
import { EventManager, EventWithContent } from 'app/core/util/event-manager.service';
import { DataUtils, FileLoadError } from 'app/core/util/data-util.service';
import { IClient } from 'app/entities/client/client.model';
import { ClientService } from 'app/entities/client/service/client.service';
import { IConvention } from 'app/entities/convention/convention.model';
import { ConventionService } from 'app/entities/convention/service/convention.service';
import { IDetailFacture, NewDetailFacture } from 'app/entities/detail-facture/detail-facture.model';
import { DetailFactureService } from 'app/entities/detail-facture/service/detail-facture.service';
import { TypeFacture } from 'app/entities/enumerations/type-facture.model';
import { StatutFacture } from 'app/entities/enumerations/statut-facture.model';
import { MotifFactureManuelle } from 'app/entities/enumerations/motif-facture-manuelle.model';
import { Validators } from '@angular/forms';
import { FactureService } from '../service/facture.service';
import { IFacture } from '../facture.model';
import { FactureFormGroup, FactureFormService } from './facture-form.service';

interface LigneFacture {
  id?: number | null;
  designation: string;
  prixUnitaire: number;
  quantite: number;
  montantHT: number;
  tauxTVA: number;
  montantTVA: number;
  montantTTC: number;
  observations: string;
  _deleted?: boolean;
}

@Component({
  selector: 'jhi-facture-update',
  templateUrl: './facture-update.component.html',
  imports: [SharedModule, FormsModule, ReactiveFormsModule],
})
export class FactureUpdateComponent implements OnInit {
  isSaving = false;
  facture: IFacture | null = null;
  typeFactureValues = Object.keys(TypeFacture);
  statutFactureValues = Object.keys(StatutFacture);
  motifValues = Object.keys(MotifFactureManuelle);

  clientsSharedCollection: IClient[] = [];
  conventionsSharedCollection: IConvention[] = [];
  lignes: LigneFacture[] = [];

  protected http = inject(HttpClient);
  protected dataUtils = inject(DataUtils);
  protected eventManager = inject(EventManager);
  protected factureService = inject(FactureService);
  protected factureFormService = inject(FactureFormService);
  protected clientService = inject(ClientService);
  protected conventionService = inject(ConventionService);
  protected detailFactureService = inject(DetailFactureService);
  protected activatedRoute = inject(ActivatedRoute);

  // eslint-disable-next-line @typescript-eslint/member-ordering
  editForm: FactureFormGroup = this.factureFormService.createFactureFormGroup();

  compareClient = (o1: IClient | null, o2: IClient | null): boolean => this.clientService.compareClient(o1, o2);

  compareConvention = (o1: IConvention | null, o2: IConvention | null): boolean => this.conventionService.compareConvention(o1, o2);

  /** Facture émise, payée ou annulée : montants, dates, partenaire et lignes sont figés (règle comptable). */
  get estEmise(): boolean {
    return !!this.facture?.id && this.facture.statut !== 'BROUILLON';
  }

  /** Statuts proposés : brouillon ou émission pour un brouillon ; statut actuel ou annulation pour une facture émise. */
  get statutOptions(): string[] {
    if (!this.estEmise) {
      return ['BROUILLON', 'EMISE'];
    }
    return this.facture?.statut === 'ANNULEE' ? ['ANNULEE'] : [this.facture!.statut!, 'ANNULEE'];
  }

  get annulationDemandee(): boolean {
    return this.editForm.get('statut')?.value === 'ANNULEE' && this.facture?.statut !== 'ANNULEE';
  }

  /** Facture produite par « Générer » (sans motif) : ses montants viennent des règles de la convention. */
  get estGeneree(): boolean {
    return !!this.facture?.id && !this.facture.motifManuel;
  }

  get motifSelectionne(): string | null {
    return this.editForm.get('motifManuel')?.value ?? null;
  }

  /** Le motif « avoir » impose le type « avoir », et inversement. */
  onMotifChange(): void {
    const type = this.editForm.get('typeFacture')?.value;
    if (this.motifSelectionne === 'AVOIR') {
      this.editForm.patchValue({ typeFacture: 'AVOIR' });
    } else if (type === 'AVOIR') {
      this.editForm.patchValue({ typeFacture: 'NORMALE' });
    }
  }

  ngOnInit(): void {
    this.activatedRoute.data.subscribe(({ facture }) => {
      this.facture = facture;
      if (!facture?.id) {
        this.editForm.patchValue({ statut: 'BROUILLON', montantTotal: 0, montantTTC: 0 });
      }
      this.editForm.get('montantTotal')?.disable();
      this.editForm.get('montantTTC')?.disable();
      if (facture?.id && facture.statut !== 'BROUILLON') {
        for (const champ of [
          'numFacture',
          'typeFacture',
          'dateFacture',
          'montantTotal',
          'montantTTC',
          'tva',
          'client',
          'convention',
          'ancienneRef',
          'motifManuel',
        ]) {
          this.editForm.get(champ)?.disable();
        }
      }
      if (!facture?.id || facture.motifManuel) {
        // facture manuelle : motif et explication obligatoires
        this.editForm.get('motifManuel')?.addValidators(Validators.required);
        this.editForm.get('observations')?.addValidators(Validators.required);
        this.editForm.get('motifManuel')?.updateValueAndValidity();
        this.editForm.get('observations')?.updateValueAndValidity();
      }
      if (facture) {
        this.updateForm(facture);
        if (facture.id) {
          this.http.get<IDetailFacture[]>(`/api/detail-factures/by-facture/${facture.id}`).subscribe(details => {
            this.lignes = details.map(d => ({
              id: d.id,
              designation: d.designation ?? '',
              prixUnitaire: Number(d.prixUnitaire ?? 0),
              quantite: d.quantite ?? 1,
              montantHT: Number(d.montantHT ?? 0),
              tauxTVA: Number(d.tauxTVA ?? 0),
              montantTVA: Number(d.montantTVA ?? 0),
              montantTTC: Number(d.montantTTC ?? 0),
              observations: d.observations ?? '',
            }));
          });
        }
      }

      this.loadRelationshipsOptions();
    });
  }

  addLigne(): void {
    this.lignes.push({
      designation: '',
      prixUnitaire: 0,
      quantite: 1,
      montantHT: 0,
      tauxTVA: 16,
      montantTVA: 0,
      montantTTC: 0,
      observations: '',
    });
  }

  removeLigne(index: number): void {
    const ligne = this.lignes[index];
    if (ligne.id) {
      ligne._deleted = true;
    } else {
      this.lignes.splice(index, 1);
    }
    this.majTotaux();
  }

  calcLigne(ligne: LigneFacture): void {
    ligne.montantHT = Math.round(ligne.prixUnitaire * ligne.quantite * 100) / 100;
    ligne.montantTVA = Math.round(((ligne.montantHT * ligne.tauxTVA) / 100) * 100) / 100;
    ligne.montantTTC = Math.round((ligne.montantHT + ligne.montantTVA) * 100) / 100;
    this.majTotaux();
  }

  /** Les totaux de la facture sont toujours la somme des lignes (non saisissables). */
  majTotaux(): void {
    if (!this.estEmise) {
      this.editForm.patchValue({ montantTotal: this.totalHT, montantTTC: this.totalTTC });
    }
  }

  get lignesActives(): LigneFacture[] {
    return this.lignes.filter(l => !l._deleted);
  }

  get totalHT(): number {
    return this.lignesActives.reduce((s, l) => s + l.montantHT, 0);
  }

  get totalTTC(): number {
    return this.lignesActives.reduce((s, l) => s + l.montantTTC, 0);
  }

  byteSize(base64String: string): string {
    return this.dataUtils.byteSize(base64String);
  }

  openFile(base64String: string, contentType: string | null | undefined): void {
    this.dataUtils.openFile(base64String, contentType);
  }

  setFileData(event: Event, field: string, isImage: boolean): void {
    this.dataUtils.loadFileToForm(event, this.editForm, field, isImage).subscribe({
      error: (err: FileLoadError) =>
        this.eventManager.broadcast(new EventWithContent<AlertError>('conventionApp.error', { ...err, key: `error.file.${err.key}` })),
    });
  }

  previousState(): void {
    window.history.back();
  }

  save(): void {
    this.isSaving = true;
    if (this.annulationDemandee && !this.editForm.get('motifAnnulation')?.value?.trim()) {
      this.isSaving = false;
      this.editForm.get('motifAnnulation')?.markAsTouched();
      return;
    }
    const facture = this.factureFormService.getFacture(this.editForm);
    const statutVoulu = facture.statut;
    if (this.estEmise) {
      // facture émise : seuls l'annulation (avec motif), l'échéance et les observations sont transmis
      this.factureService
        .update(facture as IFacture)
        .pipe(finalize(() => this.onSaveFinalize()))
        .subscribe({ next: () => this.onSaveSuccess(), error: () => this.onSaveError() });
      return;
    }
    // brouillon : enregistrer d'abord en brouillon, puis les lignes, puis émettre (le serveur recalcule les totaux)
    const brouillon = { ...facture, statut: 'BROUILLON' as const, montantTotal: this.totalHT, montantTTC: this.totalTTC };
    const save$ = brouillon.id !== null ? this.factureService.update(brouillon as IFacture) : this.factureService.create(brouillon);
    let enregistree: IFacture | null = null;

    save$
      .pipe(
        switchMap((res: HttpResponse<IFacture>) => {
          const savedFacture = res.body!;
          enregistree = savedFacture;
          const ops: Observable<any>[] = [];
          for (const ligne of this.lignes) {
            if (ligne._deleted && ligne.id) {
              ops.push(this.detailFactureService.delete(ligne.id));
            } else if (!ligne._deleted && ligne.id) {
              const dto: IDetailFacture = {
                id: ligne.id,
                designation: ligne.designation,
                prixUnitaire: ligne.prixUnitaire,
                quantite: ligne.quantite,
                montantHT: ligne.montantHT,
                tauxTVA: ligne.tauxTVA,
                montantTVA: ligne.montantTVA,
                montantTTC: ligne.montantTTC,
                observations: ligne.observations,
                facture: { id: savedFacture.id! },
              };
              ops.push(this.detailFactureService.update(dto));
            } else if (!ligne._deleted && !ligne.id) {
              const dto: NewDetailFacture = {
                id: null,
                designation: ligne.designation,
                prixUnitaire: ligne.prixUnitaire,
                quantite: ligne.quantite,
                montantHT: ligne.montantHT,
                tauxTVA: ligne.tauxTVA,
                montantTVA: ligne.montantTVA,
                montantTTC: ligne.montantTTC,
                observations: ligne.observations,
                facture: { id: savedFacture.id! },
              };
              ops.push(this.detailFactureService.create(dto));
            }
          }
          return ops.length > 0 ? forkJoin(ops) : of([]);
        }),
        switchMap(() =>
          statutVoulu && statutVoulu !== 'BROUILLON' && enregistree
            ? this.factureService.update({ ...enregistree, statut: statutVoulu })
            : of(null),
        ),
        finalize(() => this.onSaveFinalize()),
      )
      .subscribe({
        next: () => this.onSaveSuccess(),
        error: () => this.onSaveError(),
      });
  }

  protected subscribeToSaveResponse(_result: Observable<HttpResponse<IFacture>>): void {
    // kept for compatibility — actual save is in save()
  }

  protected onSaveSuccess(): void {
    this.previousState();
  }

  protected onSaveError(): void {
    // Api for inheritance.
  }

  protected onSaveFinalize(): void {
    this.isSaving = false;
  }

  protected updateForm(facture: IFacture): void {
    this.facture = facture;
    this.factureFormService.resetForm(this.editForm, facture);

    this.clientsSharedCollection = this.clientService.addClientToCollectionIfMissing<IClient>(this.clientsSharedCollection, facture.client);
    this.conventionsSharedCollection = this.conventionService.addConventionToCollectionIfMissing<IConvention>(
      this.conventionsSharedCollection,
      facture.convention,
    );
  }

  protected loadRelationshipsOptions(): void {
    this.clientService
      .query()
      .pipe(map((res: HttpResponse<IClient[]>) => res.body ?? []))
      .pipe(map((clients: IClient[]) => this.clientService.addClientToCollectionIfMissing<IClient>(clients, this.facture?.client)))
      .subscribe((clients: IClient[]) => (this.clientsSharedCollection = clients));

    this.conventionService
      .query()
      .pipe(map((res: HttpResponse<IConvention[]>) => res.body ?? []))
      .pipe(
        map((conventions: IConvention[]) =>
          this.conventionService.addConventionToCollectionIfMissing<IConvention>(conventions, this.facture?.convention),
        ),
      )
      .subscribe((conventions: IConvention[]) => (this.conventionsSharedCollection = conventions));
  }
}
