import dayjs from 'dayjs/esm';
import { IClient } from 'app/entities/client/client.model';
import { StatutConvention } from 'app/entities/enumerations/statut-convention.model';
import { TypeConvention } from 'app/entities/enumerations/type-convention.model';
import { EtapeApprobation } from 'app/entities/enumerations/etape-approbation.model';
import { PeriodeEcheance } from 'app/entities/enumerations/periode-echeance.model';
import { CategorieConvention } from 'app/entities/enumerations/categorie-convention.model';
import { SousTypeMinistere } from 'app/entities/enumerations/sous-type-ministere.model';
import { BaseAnnuelle } from 'app/entities/enumerations/base-annuelle.model';

export interface IConvention {
  id: number;
  numConvention?: number | null;
  dateSignConv?: dayjs.Dayjs | null;
  dateDebutConv?: dayjs.Dayjs | null;
  periodeEcheance?: keyof typeof PeriodeEcheance | null;
  redevance?: number | null;
  nomResponsable?: string | null;
  statut?: keyof typeof StatutConvention | null;
  dateCreation?: dayjs.Dayjs | null;
  dateModification?: dayjs.Dayjs | null;
  client?: Pick<IClient, 'id' | 'nomClient'> | null;
  typeConvention?: keyof typeof TypeConvention | null;
  objet?: string | null;
  directionResponsable?: string | null;
  referenceJuridique?: string | null;
  numeroEngagement?: string | null;
  dateVisaControleur?: dayjs.Dayjs | null;
  valeurTotale?: number | null;
  renouvelable?: boolean | null;
  nombreRenouvellements?: number | null;
  conditionsResiliation?: string | null;
  penalites?: string | null;
  etapeApprobation?: keyof typeof EtapeApprobation | null;
  commentaireRejet?: string | null;
  createdByUniteId?: number | null;
  createdByUniteNom?: string | null;
  // Catégorie de convention (type de partenaire)
  categorieConvention?: keyof typeof CategorieConvention | null;
  // Montant initial commun (divisé en 2 : signature + livraison)
  montantInitial?: number | null;
  montantASignature?: number | null;
  montantALivraison?: number | null;
  montantSupplementSignature?: number | null;
  libelleSupplementSignature?: string | null;
  montantSupplementLivraison?: number | null;
  libelleSupplementLivraison?: string | null;
  dateLivraisonService?: dayjs.Dayjs | null;
  // Opérateur Télécom : facturation mensuelle par unités avec palier
  prixUnitaireBase?: number | null;
  seuilUnites?: number | null;
  prixUnitaireReduit?: number | null;
  // Banque : forfait mensuel fixe
  montantMensuelBanque?: number | null;
  // Ministère : annuel fixe ou par unités
  sousTypeMinistere?: keyof typeof SousTypeMinistere | null;
  baseAnnuelle?: keyof typeof BaseAnnuelle | null;
  montantAnnuelFixe?: number | null;
  nombreUnitesAnnuel?: number | null;
  prixUnitaireMinistere?: number | null;
}

export type NewConvention = Omit<IConvention, 'id'> & { id: null };
