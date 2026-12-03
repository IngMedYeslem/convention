import dayjs from 'dayjs/esm';
import { IConvention } from 'app/entities/convention/convention.model';
import { TypeAvenant } from 'app/entities/enumerations/type-avenant.model';
import { StatutAvenant } from 'app/entities/enumerations/statut-avenant.model';

export interface IAvenant {
  id: number;
  numeroAvenant?: number | null;
  dateSignature?: dayjs.Dayjs | null;
  typeAvenant?: keyof typeof TypeAvenant | null;
  objet?: string | null;
  nouvelleEcheance?: dayjs.Dayjs | null;
  montantAdditionnel?: number | null;
  modificationsClauses?: string | null;
  statut?: keyof typeof StatutAvenant | null;
  dateCreation?: dayjs.Dayjs | null;
  /** Révision des tarifs (null = inchangé), applicable dès la date de signature. */
  nouveauPrixUnitaireBase?: number | null;
  nouveauSeuilUnites?: number | null;
  nouveauPrixUnitaireReduit?: number | null;
  nouveauMontantMensuelBanque?: number | null;
  nouveauMontantAnnuelFixe?: number | null;
  nouveauPrixUnitaireMinistere?: number | null;
  convention?: Pick<IConvention, 'id' | 'numConvention'> | null;
}

export type NewAvenant = Omit<IAvenant, 'id'> & { id: null };
