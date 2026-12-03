export const BaseAnnuelle = {
  ANNEE_CIVILE: 'ANNEE_CIVILE',
  ANNEE_CONTRACTUELLE_DEBUT: 'ANNEE_CONTRACTUELLE_DEBUT',
  ANNEE_CONTRACTUELLE_FIN: 'ANNEE_CONTRACTUELLE_FIN',
} as const;

export type BaseAnnuelle = (typeof BaseAnnuelle)[keyof typeof BaseAnnuelle];
