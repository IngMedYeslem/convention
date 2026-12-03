package com.convention.domain.enumeration;

/**
 * Découpage des années facturées d'une convention annuelle.
 * <ul>
 *   <li>{@link #ANNEE_CIVILE} : année civile, facturée en janvier ; la première année au prorata des mois restants (défaut).</li>
 *   <li>{@link #ANNEE_CONTRACTUELLE_DEBUT} : année comptée de date à date depuis le début de la convention, montant complet,
 *       exigible au début de chaque année contractuelle.</li>
 *   <li>{@link #ANNEE_CONTRACTUELLE_FIN} : idem, exigible à la fin de chaque année contractuelle.</li>
 * </ul>
 */
public enum BaseAnnuelle {
    ANNEE_CIVILE,
    ANNEE_CONTRACTUELLE_DEBUT,
    ANNEE_CONTRACTUELLE_FIN,
}
