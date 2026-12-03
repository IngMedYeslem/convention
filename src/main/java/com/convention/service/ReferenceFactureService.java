package com.convention.service;

import com.convention.repository.FactureRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/**
 * Référence officielle des factures : AAAA/CV/NNN (année d'émission, séquence annuelle sur au moins 3 chiffres).
 * Stockée dans {@code ancienneRef} ; {@code numFacture} reste un identifiant technique interne.
 */
@Service
public class ReferenceFactureService {

    private final FactureRepository factureRepository;

    public ReferenceFactureService(FactureRepository factureRepository) {
        this.factureRepository = factureRepository;
    }

    /** Prochaine référence de l'année en cours, à partir de la plus grande séquence déjà attribuée. */
    public synchronized String prochaine() {
        int annee = LocalDate.now().getYear();
        String prefixe = annee + "/CV/";
        int max = 0;
        for (String ref : factureRepository.findReferencesCommencantPar(prefixe + "%")) {
            try {
                max = Math.max(max, Integer.parseInt(ref.substring(prefixe.length()).trim()));
            } catch (NumberFormatException | IndexOutOfBoundsException ignored) {
                // référence saisie hors format : ignorée pour la séquence
            }
        }
        return String.format("%s%03d", prefixe, max + 1);
    }
}
