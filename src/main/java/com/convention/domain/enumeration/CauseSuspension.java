package com.convention.domain.enumeration;

/**
 * Cause d'une suspension de convention ; elle détermine si les mois suspendus restent facturés.
 */
public enum CauseSuspension {
    /** Imputable au client (non-paiement, manquement) : les mois suspendus restent dus. */
    CLIENT,
    /** Imputable à l'Agence ou d'accord entre les parties : les mois suspendus ne sont pas facturés. */
    AGENCE,
}
