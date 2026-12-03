export interface IFactureGlobaleLigne {
  factureId: number;
  reference: string;
  dateFacture: string | null;
  typeFacture: string | null;
  libelle: string | null;
  montantHT: number;
  montantTVA: number;
  montantTTC: number;
  montantPaye: number;
  statut: string | null;
}

export interface IFactureGlobale {
  id: number;
  reference: string;
  dateFacture: string;
  statut: 'EMISE' | 'ANNULEE' | string;
  payee: boolean;
  montantHT: number;
  montantTVA: number;
  montantTTC: number;
  montantPaye: number;
  resteAPayer: number;
  observations: string | null;
  motifAnnulation: string | null;
  clientId: number | null;
  nomClient: string | null;
  conventionId: number | null;
  numConvention: number | null;
  factures: IFactureGlobaleLigne[];
}
