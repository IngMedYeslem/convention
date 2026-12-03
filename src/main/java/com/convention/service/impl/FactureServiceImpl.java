package com.convention.service.impl;

import com.convention.domain.DetailFactureEntity;
import com.convention.domain.FactureEntity;
import com.convention.domain.enumeration.StatutFacture;
import com.convention.repository.ClientRepository;
import com.convention.repository.ConventionRepository;
import com.convention.repository.DetailFactureRepository;
import com.convention.repository.FactureRepository;
import com.convention.repository.PaymentRepository;
import com.convention.service.DataScopeService;
import com.convention.service.FactureGenerationService;
import com.convention.service.FactureService;
import com.convention.service.JournalAuditService;
import com.convention.service.ReferenceFactureService;
import com.convention.service.dto.FactureDTO;
import com.convention.service.mapper.FactureMapper;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.convention.domain.FactureEntity}.
 */
@Service
@Transactional
public class FactureServiceImpl implements FactureService {

    private static final Logger LOG = LoggerFactory.getLogger(FactureServiceImpl.class);

    private final FactureRepository factureRepository;
    private final ClientRepository clientRepository;
    private final ConventionRepository conventionRepository;
    private final FactureMapper factureMapper;
    private final ReferenceFactureService referenceFactureService;
    private final FactureGenerationService factureGenerationService;
    private final DataScopeService dataScopeService;
    private final DetailFactureRepository detailFactureRepository;
    private final PaymentRepository paymentRepository;
    private final JournalAuditService journal;
    private final com.convention.repository.FactureGlobaleRepository factureGlobaleRepository;

    public FactureServiceImpl(
        FactureRepository factureRepository,
        ClientRepository clientRepository,
        ConventionRepository conventionRepository,
        FactureMapper factureMapper,
        ReferenceFactureService referenceFactureService,
        FactureGenerationService factureGenerationService,
        DataScopeService dataScopeService,
        DetailFactureRepository detailFactureRepository,
        PaymentRepository paymentRepository,
        JournalAuditService journal,
        com.convention.repository.FactureGlobaleRepository factureGlobaleRepository
    ) {
        this.factureGlobaleRepository = factureGlobaleRepository;
        this.detailFactureRepository = detailFactureRepository;
        this.paymentRepository = paymentRepository;
        this.journal = journal;
        this.factureRepository = factureRepository;
        this.clientRepository = clientRepository;
        this.conventionRepository = conventionRepository;
        this.factureMapper = factureMapper;
        this.referenceFactureService = referenceFactureService;
        this.factureGenerationService = factureGenerationService;
        this.dataScopeService = dataScopeService;
    }

    /** Saisir, modifier ou supprimer une facture à la main est réservé à la Direction (les autres utilisent « Générer »). */
    private void verifierDirection() {
        if (!dataScopeService.estDirection()) {
            throw new BadRequestAlertException(
                "Seule la Direction peut saisir, modifier ou supprimer une facture à la main",
                "facture",
                "manuelle.directionseule"
            );
        }
    }

    private void resolveAssociations(FactureEntity factureEntity, FactureDTO factureDTO) {
        if (factureDTO.getClient() != null && factureDTO.getClient().getId() != null) {
            factureEntity.setClient(clientRepository.getReferenceById(factureDTO.getClient().getId()));
        }
        if (factureDTO.getConvention() != null && factureDTO.getConvention().getId() != null) {
            factureEntity.setConvention(conventionRepository.getReferenceById(factureDTO.getConvention().getId()));
        }
    }

    @Override
    public FactureDTO save(FactureDTO factureDTO) {
        LOG.debug("Request to save Facture : {}", factureDTO);
        verifierDirection();
        FactureEntity factureEntity = factureMapper.toEntity(factureDTO);
        resolveAssociations(factureEntity, factureDTO);
        // Une facture saisie à la main naît en brouillon : ses lignes sont ajoutées, puis elle est émise (totaux recalculés).
        factureEntity.setStatut(StatutFacture.BROUILLON);
        factureEntity.setMotifAnnulation(null);
        factureGenerationService.verifierFactureManuelle(factureEntity, true);
        if (factureEntity.getAncienneRef() == null || factureEntity.getAncienneRef().isBlank()) {
            factureEntity.setAncienneRef(referenceFactureService.prochaine());
        } else {
            verifierReferenceLibre(factureEntity.getAncienneRef().trim(), null);
            factureEntity.setAncienneRef(factureEntity.getAncienneRef().trim());
        }
        if (factureEntity.getDateCreation() == null) {
            factureEntity.setDateCreation(Instant.now());
        }
        factureEntity = factureRepository.save(factureEntity);
        journal.tracer(
            "FACTURE",
            factureEntity.getId(),
            factureEntity.getAncienneRef(),
            "CREATION_MANUELLE",
            "Motif : " + factureEntity.getMotifManuel() + " — " + factureEntity.getObservations()
        );
        return factureMapper.toDto(factureEntity);
    }

    /** La référence officielle AAAA/CV/NNN est unique. */
    private void verifierReferenceLibre(String reference, Long id) {
        boolean prise = id == null
            ? factureRepository.existsByAncienneRef(reference)
            : factureRepository.existsByAncienneRefAndIdNot(reference, id);
        if (prise) {
            throw new BadRequestAlertException(
                "La référence " + reference + " est déjà attribuée",
                "facture",
                "referenceexistante",
                Map.of("ref", reference)
            );
        }
    }

    @Override
    public FactureDTO update(FactureDTO factureDTO) {
        LOG.debug("Request to update Facture : {}", factureDTO);
        verifierDirection();
        FactureEntity existante = factureRepository
            .findById(factureDTO.getId())
            .orElseThrow(() -> new BadRequestAlertException("Facture introuvable", "facture", "idnotfound"));
        FactureEntity demande = factureMapper.toEntity(factureDTO);
        resolveAssociations(demande, factureDTO);
        return factureMapper.toDto(appliquer(existante, demande));
    }

    @Override
    public Optional<FactureDTO> partialUpdate(FactureDTO factureDTO) {
        LOG.debug("Request to partially update Facture : {}", factureDTO);
        verifierDirection();
        return factureRepository
            .findById(factureDTO.getId())
            .map(existante -> {
                FactureDTO complet = factureMapper.toDto(existante);
                FactureEntity demande = factureMapper.toEntity(complet);
                resolveAssociations(demande, complet);
                factureMapper.partialUpdate(demande, factureDTO);
                resolveAssociations(demande, factureDTO);
                return appliquer(existante, demande);
            })
            .map(factureMapper::toDto);
    }

    /**
     * Règles comptables :
     * <ul>
     * <li>brouillon : modifiable librement ; à l'émission, les totaux sont recalculés depuis les lignes ;</li>
     * <li>émise / payée : montants, dates, partenaire, convention, type et référence figés ; seules l'échéance et
     * les observations changent ; le statut payé/émis suit les paiements ; l'annulation exige un motif et aucun paiement ;</li>
     * <li>annulée : plus aucune modification.</li>
     * </ul>
     */
    private FactureEntity appliquer(FactureEntity existante, FactureEntity demande) {
        StatutFacture avant = existante.getStatut();
        String ref = existante.getAncienneRef();
        if (avant == StatutFacture.ANNULEE) {
            throw new BadRequestAlertException("Une facture annulée ne se modifie plus", "facture", "facture.annulee");
        }
        if (avant == StatutFacture.BROUILLON) {
            demande.setDateCreation(existante.getDateCreation());
            if (demande.getStatut() == StatutFacture.ANNULEE) {
                exigerMotifAnnulation(demande.getMotifAnnulation());
            }
            factureGenerationService.verifierFactureManuelle(demande, false);
            if (demande.getAncienneRef() == null || demande.getAncienneRef().isBlank()) {
                demande.setAncienneRef(ref);
            } else {
                demande.setAncienneRef(demande.getAncienneRef().trim());
                verifierReferenceLibre(demande.getAncienneRef(), demande.getId());
            }
            if (demande.getStatut() != StatutFacture.BROUILLON && demande.getStatut() != StatutFacture.ANNULEE) {
                recalculerTotaux(demande);
                demande.setStatut(StatutFacture.EMISE);
            }
            FactureEntity f = factureRepository.save(demande);
            String action = f.getStatut() == StatutFacture.EMISE
                ? "EMISSION"
                : f.getStatut() == StatutFacture.ANNULEE ? "ANNULATION" : "MODIFICATION";
            journal.tracer("FACTURE", f.getId(), f.getAncienneRef(), action, resume(f));
            return f;
        }
        // facture émise, payée ou impayée
        List<String> figes = champsModifies(existante, demande);
        if (!figes.isEmpty()) {
            throw new BadRequestAlertException(
                "Une facture émise ne se modifie pas (" + String.join(", ", figes) + ") : annulez-la puis émettez-en une nouvelle",
                "facture",
                "facture.emisenonmodifiable",
                Map.of("champs", String.join(", ", figes))
            );
        }
        if (demande.getStatut() == StatutFacture.ANNULEE) {
            exigerMotifAnnulation(demande.getMotifAnnulation());
            var globales = factureGlobaleRepository.findActivesContenant(existante.getId(), StatutFacture.ANNULEE);
            if (!globales.isEmpty()) {
                throw new BadRequestAlertException(
                    "La facture fait partie de la facture globale " + globales.get(0).getReference() + " : annulez d'abord celle-ci",
                    "facture",
                    "facture.dansfactureglobale",
                    Map.of("globale", globales.get(0).getReference())
                );
            }
            if (!paymentRepository.findByFactureId(existante.getId()).isEmpty()) {
                throw new BadRequestAlertException(
                    "La facture a des paiements enregistrés : elle ne peut pas être annulée",
                    "facture",
                    "facture.paiementsexistants"
                );
            }
            existante.setStatut(StatutFacture.ANNULEE);
            existante.setMotifAnnulation(demande.getMotifAnnulation().trim());
            FactureEntity f = factureRepository.save(existante);
            journal.tracer("FACTURE", f.getId(), ref, "ANNULATION", "Motif : " + f.getMotifAnnulation() + " — " + resume(f));
            return f;
        }
        if (demande.getStatut() != null && demande.getStatut() != avant) {
            throw new BadRequestAlertException(
                "Le statut payé / émis suit les paiements enregistrés ; seule l'annulation se fait à la main",
                "facture",
                "facture.statutautomatique"
            );
        }
        existante.setObservations(demande.getObservations());
        existante.setDateEcheance(demande.getDateEcheance());
        FactureEntity f = factureRepository.save(existante);
        journal.tracer("FACTURE", f.getId(), ref, "MODIFICATION", "Échéance / observations");
        return f;
    }

    private static void exigerMotifAnnulation(String motif) {
        if (motif == null || motif.isBlank()) {
            throw new BadRequestAlertException("Le motif d'annulation est obligatoire", "facture", "facture.motifannulation");
        }
    }

    /** Le total de la facture est toujours la somme de ses lignes (HT, TVA, TTC). */
    private void recalculerTotaux(FactureEntity f) {
        List<DetailFactureEntity> lignes = detailFactureRepository.findByFactureId(f.getId());
        if (lignes.isEmpty()) {
            throw new BadRequestAlertException("Ajoutez au moins une ligne avant d'émettre la facture", "facture", "facture.sanslignes");
        }
        BigDecimal ht = BigDecimal.ZERO;
        BigDecimal ttc = BigDecimal.ZERO;
        for (DetailFactureEntity l : lignes) {
            ht = ht.add(l.getMontantHT() != null ? l.getMontantHT() : BigDecimal.ZERO);
            ttc = ttc.add(l.getMontantTTC() != null ? l.getMontantTTC() : BigDecimal.ZERO);
        }
        f.setMontantTotal(ht.setScale(2, RoundingMode.HALF_UP));
        f.setMontantTTC(ttc.setScale(2, RoundingMode.HALF_UP));
        BigDecimal taux = lignes.get(0).getTauxTVA();
        if (taux != null && lignes.stream().allMatch(l -> taux.compareTo(l.getTauxTVA() == null ? BigDecimal.ZERO : l.getTauxTVA()) == 0)) {
            f.setTva(taux);
        }
    }

    private static List<String> champsModifies(FactureEntity a, FactureEntity b) {
        List<String> c = new ArrayList<>();
        if (!memeMontant(a.getMontantTotal(), b.getMontantTotal())) c.add("montant HT");
        if (b.getMontantTTC() != null && !memeMontant(a.getMontantTTC(), b.getMontantTTC())) c.add("montant TTC");
        if (b.getTva() != null && !memeMontant(a.getTva(), b.getTva())) c.add("TVA");
        if (!Objects.equals(a.getDateFacture(), b.getDateFacture())) c.add("date");
        if (!Objects.equals(a.getTypeFacture(), b.getTypeFacture())) c.add("type");
        if (!Objects.equals(id(a.getClient()), id(b.getClient()))) c.add("partenaire");
        if (!Objects.equals(id(a.getConvention()), id(b.getConvention()))) c.add("convention");
        if (
            b.getAncienneRef() != null && !b.getAncienneRef().isBlank() && !Objects.equals(a.getAncienneRef(), b.getAncienneRef().trim())
        ) c.add("référence");
        if (!Objects.equals(a.getNumFacture(), b.getNumFacture())) c.add("numéro");
        return c;
    }

    private static boolean memeMontant(BigDecimal x, BigDecimal y) {
        if (x == null || y == null) return x == null && y == null;
        return x.compareTo(y) == 0;
    }

    private static Long id(Object o) {
        if (o instanceof com.convention.domain.ClientEntity c) return c.getId();
        if (o instanceof com.convention.domain.ConventionEntity c) return c.getId();
        return null;
    }

    private static String resume(FactureEntity f) {
        return "HT " + f.getMontantTotal() + " / TTC " + f.getMontantTTC() + " — " + f.getDateFacture() + " — statut " + f.getStatut();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FactureDTO> findOne(Long id) {
        LOG.debug("Request to get Facture : {}", id);
        return factureRepository.findById(id).map(factureMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete Facture : {}", id);
        verifierDirection();
        FactureEntity f = factureRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Facture introuvable", "facture", "idnotfound"));
        // continuité de la numérotation : une facture émise ne disparaît jamais, elle s'annule
        if (f.getStatut() != StatutFacture.BROUILLON) {
            throw new BadRequestAlertException(
                "Seul un brouillon se supprime ; une facture émise s'annule avec un motif",
                "facture",
                "facture.suppressioninterdite"
            );
        }
        detailFactureRepository.deleteAll(detailFactureRepository.findByFactureId(id));
        factureRepository.delete(f);
        journal.tracer("FACTURE", id, f.getAncienneRef(), "SUPPRESSION_BROUILLON", resume(f));
    }
}
