import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, catchError, of } from 'rxjs';

/** Données officielles de l'Agence imprimées sur la facture et la lettre de paiement (modifiables dans Administration). */
export interface ParametreAgence {
  nif: string | null;
  adresse: string | null;
  telephone: string | null;
  email: string | null;
  compteTresor: string | null;
  compteOperation: string | null;
  /** Vrai tant que les valeurs provisoires n'ont pas été remplacées. */
  provisoire?: boolean | null;
  dateModification?: string | null;
  modifiePar?: string | null;
}

/** Valeurs utilisées si le serveur ne répond pas. */
export const AGENCE: ParametreAgence = {
  nif: null,
  adresse: null,
  telephone: null,
  email: null,
  compteTresor: '430300855',
  compteOperation: '3211001',
};

@Injectable({ providedIn: 'root' })
export class ParametreAgenceService {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/parametres-agence';

  lire(): Observable<ParametreAgence> {
    return this.http.get<ParametreAgence>(this.url).pipe(catchError(() => of(AGENCE)));
  }

  modifier(p: ParametreAgence): Observable<ParametreAgence> {
    return this.http.put<ParametreAgence>(this.url, p);
  }
}
