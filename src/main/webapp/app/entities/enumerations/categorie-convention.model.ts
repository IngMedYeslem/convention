export const CategorieConvention = {
  MENSUEL_CONSOMMATION: 'MENSUEL_CONSOMMATION',
  MONTANT_FIXE_MENSUEL: 'MONTANT_FIXE_MENSUEL',
  ANNUEL: 'ANNUEL',
} as const;

export type CategorieConvention = (typeof CategorieConvention)[keyof typeof CategorieConvention];
