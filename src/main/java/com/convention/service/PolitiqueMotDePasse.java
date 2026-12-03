package com.convention.service;

import com.convention.web.rest.errors.BadRequestAlertException;
import java.security.SecureRandom;

/**
 * Politique de mot de passe (inspirée des recommandations NIST SP 800-63B / ANSSI) :
 * 10 caractères au moins, au moins une lettre et un chiffre, différent de l'identifiant,
 * hors liste des mots de passe triviaux.
 */
public final class PolitiqueMotDePasse {

    public static final int LONGUEUR_MIN = 10;
    private static final String[] TRIVIAUX = {
        "1234567890",
        "0123456789",
        "azertyuiop",
        "motdepasse",
        "password12",
        "anrpts2026",
        "convention",
    };
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private PolitiqueMotDePasse() {}

    public static void verifier(String motDePasse, String login) {
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MIN || motDePasse.length() > 100) {
            throw erreur("Le mot de passe doit contenir au moins " + LONGUEUR_MIN + " caractères");
        }
        if (!motDePasse.matches(".*\\p{L}.*") || !motDePasse.matches(".*\\d.*")) {
            throw erreur("Le mot de passe doit contenir au moins une lettre et un chiffre");
        }
        if (login != null && motDePasse.toLowerCase().contains(login.toLowerCase())) {
            throw erreur("Le mot de passe ne doit pas contenir l'identifiant");
        }
        for (String t : TRIVIAUX) {
            if (motDePasse.toLowerCase().startsWith(t)) {
                throw erreur("Ce mot de passe est trop courant");
            }
        }
    }

    /** Mot de passe provisoire aléatoire (12 caractères, lettres et chiffres). */
    public static String provisoire() {
        StringBuilder sb = new StringBuilder();
        while (sb.length() < 12 || !sb.toString().matches(".*\\d.*") || !sb.toString().matches(".*[A-Za-z].*")) {
            if (sb.length() >= 12) sb.setLength(0);
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private static BadRequestAlertException erreur(String message) {
        return new BadRequestAlertException(message, "compte", "motdepasse.politique");
    }
}
