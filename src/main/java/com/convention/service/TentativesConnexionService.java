package com.convention.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Protection contre les essais de mot de passe : après 5 échecs en 15 minutes, l'identifiant
 * est verrouillé 15 minutes (recommandation OWASP ASVS 2.2).
 */
@Service
public class TentativesConnexionService {

    public static final int MAX_ECHECS = 5;
    public static final Duration FENETRE = Duration.ofMinutes(15);
    public static final Duration VERROU = Duration.ofMinutes(15);

    private record Etat(int echecs, Instant premier, Instant verrouilleJusqua) {}

    private final Map<String, Etat> etats = new ConcurrentHashMap<>();

    /** Minutes restantes de verrouillage, 0 si l'identifiant n'est pas verrouillé. */
    public long minutesVerrouillage(String login) {
        Etat e = etats.get(cle(login));
        if (e == null || e.verrouilleJusqua() == null) return 0;
        long s = Duration.between(Instant.now(), e.verrouilleJusqua()).getSeconds();
        return s > 0 ? (s + 59) / 60 : 0;
    }

    /** Enregistre un échec ; renvoie vrai si l'identifiant vient d'être verrouillé. */
    public boolean echec(String login) {
        Instant now = Instant.now();
        Etat e = etats.get(cle(login));
        if (e == null || e.premier().plus(FENETRE).isBefore(now) || (e.verrouilleJusqua() != null && e.verrouilleJusqua().isBefore(now))) {
            e = new Etat(0, now, null);
        }
        int n = e.echecs() + 1;
        boolean verrou = n >= MAX_ECHECS;
        etats.put(cle(login), new Etat(n, e.premier(), verrou ? now.plus(VERROU) : null));
        return verrou;
    }

    public void succes(String login) {
        etats.remove(cle(login));
    }

    private static String cle(String login) {
        return login == null ? "" : login.trim().toLowerCase();
    }
}
