package com.convention.domain.enumeration;

/**
 * Raison pour laquelle une facture est saisie à la main au lieu d'être générée.
 * Les factures générées n'ont pas de motif.
 */
public enum MotifFactureManuelle {
    FACTURE_ANTERIEURE, // facture émise avant l'application (papier, ancien système)
    PRESTATION_HORS_TARIF, // prestation ponctuelle hors redevance : ignorée par le contrôle de facturation
    AVOIR, // remboursement / correction en faveur du partenaire
    AUTRE,
}
