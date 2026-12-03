export const SousTypeMinistere = {
  MONTANT_FIXE_ANNUEL: 'MONTANT_FIXE_ANNUEL',
  BASE_UNITES_ANNUELLES: 'BASE_UNITES_ANNUELLES',
} as const;

export type SousTypeMinistere = (typeof SousTypeMinistere)[keyof typeof SousTypeMinistere];
