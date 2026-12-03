package com.convention.service.impl;

import com.convention.domain.FactureEntity;
import com.convention.domain.PaymentEntity;
import com.convention.domain.enumeration.StatutFacture;
import com.convention.repository.FactureRepository;
import com.convention.repository.PaymentRepository;
import com.convention.service.DataScopeService;
import com.convention.service.JournalAuditService;
import com.convention.service.PaymentService;
import com.convention.service.dto.PaymentDTO;
import com.convention.service.mapper.PaymentMapper;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private static final Logger LOG = LoggerFactory.getLogger(PaymentServiceImpl.class);

    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final FactureRepository factureRepository;

    private final DataScopeService dataScopeService;
    private final JournalAuditService journal;

    public PaymentServiceImpl(
        PaymentRepository paymentRepository,
        PaymentMapper paymentMapper,
        FactureRepository factureRepository,
        DataScopeService dataScopeService,
        JournalAuditService journal
    ) {
        this.dataScopeService = dataScopeService;
        this.journal = journal;
        this.paymentRepository = paymentRepository;
        this.paymentMapper = paymentMapper;
        this.factureRepository = factureRepository;
    }

    private void resolveAssociations(PaymentEntity entity, PaymentDTO dto) {
        if (dto.getFacture() != null && dto.getFacture().getId() != null) {
            entity.setFacture(factureRepository.getReferenceById(dto.getFacture().getId()));
        }
    }

    @Override
    public PaymentDTO save(PaymentDTO paymentDTO) {
        LOG.debug("Request to save Payment : {}", paymentDTO);
        verifierAgent();
        PaymentEntity paymentEntity = paymentMapper.toEntity(paymentDTO);
        resolveAssociations(paymentEntity, paymentDTO);
        verifierPaiement(paymentEntity, null);
        if (paymentEntity.getDateCreation() == null) {
            paymentEntity.setDateCreation(Instant.now());
        }
        paymentEntity = paymentRepository.save(paymentEntity);
        actualiserStatutFacture(paymentEntity.getFacture());
        journal.tracer("PAIEMENT", paymentEntity.getId(), paymentEntity.getNumPaiement(), "CREATION", resume(paymentEntity));
        return paymentMapper.toDto(paymentEntity);
    }

    @Override
    public PaymentDTO update(PaymentDTO paymentDTO) {
        LOG.debug("Request to update Payment : {}", paymentDTO);
        verifierDirection();
        PaymentEntity avant = paymentRepository
            .findById(paymentDTO.getId())
            .orElseThrow(() -> new BadRequestAlertException("Paiement introuvable", "payment", "idnotfound"));
        String ancien = resume(avant);
        FactureEntity ancienneFacture = avant.getFacture();
        PaymentEntity paymentEntity = paymentMapper.toEntity(paymentDTO);
        resolveAssociations(paymentEntity, paymentDTO);
        paymentEntity.setDateCreation(avant.getDateCreation());
        verifierPaiement(paymentEntity, avant.getId());
        paymentEntity = paymentRepository.save(paymentEntity);
        actualiserStatutFacture(paymentEntity.getFacture());
        if (
            ancienneFacture != null &&
            paymentEntity.getFacture() != null &&
            !ancienneFacture.getId().equals(paymentEntity.getFacture().getId())
        ) {
            actualiserStatutFacture(ancienneFacture);
        }
        journal.tracer(
            "PAIEMENT",
            paymentEntity.getId(),
            paymentEntity.getNumPaiement(),
            "MODIFICATION",
            "Avant : " + ancien + " | Après : " + resume(paymentEntity)
        );
        return paymentMapper.toDto(paymentEntity);
    }

    @Override
    public Optional<PaymentDTO> partialUpdate(PaymentDTO paymentDTO) {
        LOG.debug("Request to partially update Payment : {}", paymentDTO);
        verifierDirection();

        return paymentRepository
            .findById(paymentDTO.getId())
            .map(existingPayment -> {
                String ancien = resume(existingPayment);
                paymentMapper.partialUpdate(existingPayment, paymentDTO);
                verifierPaiement(existingPayment, existingPayment.getId());
                journal.tracer(
                    "PAIEMENT",
                    existingPayment.getId(),
                    existingPayment.getNumPaiement(),
                    "MODIFICATION",
                    "Avant : " + ancien + " | Après : " + resume(existingPayment)
                );
                return existingPayment;
            })
            .map(paymentRepository::save)
            .map(saved -> {
                actualiserStatutFacture(saved.getFacture());
                return saved;
            })
            .map(paymentMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentDTO> findAll(Pageable pageable) {
        LOG.debug("Request to get all Payments");
        return paymentRepository.findAll(pageable).map(paymentMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentDTO> findOne(Long id) {
        LOG.debug("Request to get Payment : {}", id);
        return paymentRepository.findById(id).map(paymentMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete Payment : {}", id);
        verifierDirection();
        PaymentEntity p = paymentRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Paiement introuvable", "payment", "idnotfound"));
        journal.tracer("PAIEMENT", id, p.getNumPaiement(), "SUPPRESSION", resume(p));
        FactureEntity facture = p.getFacture();
        paymentRepository.deleteById(id);
        paymentRepository.flush();
        actualiserStatutFacture(facture);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentDTO> findByFactureId(Long factureId) {
        return paymentRepository.findByFactureId(factureId).stream().map(paymentMapper::toDto).toList();
    }

    /** Enregistrer un paiement : un agent rattaché à une unité (pas le compte technique administrateur). */
    private void verifierAgent() {
        if (dataScopeService.niveauCourant().isEmpty()) {
            throw new BadRequestAlertException(
                "Les paiements sont enregistrés par un agent rattaché à une unité",
                "payment",
                "paiement.agentseul"
            );
        }
    }

    /** Corriger ou supprimer un paiement enregistré : la Direction seule, avec trace au journal. */
    private void verifierDirection() {
        if (!dataScopeService.estDirection()) {
            throw new BadRequestAlertException("Seule la Direction corrige ou supprime un paiement", "payment", "paiement.directionseule");
        }
    }

    /**
     * Exactitude : montant positif, date ni future ni antérieure à la facture, facture émise (ni brouillon ni annulée),
     * total des paiements ≤ montant TTC, numéro de paiement unique.
     */
    private void verifierPaiement(PaymentEntity p, Long idExclu) {
        if (p.getMontant() == null || p.getMontant().signum() <= 0) {
            throw new BadRequestAlertException("Le montant doit être positif", "payment", "paiement.montantinvalide");
        }
        if (p.getDatePaiement() != null && p.getDatePaiement().isAfter(LocalDate.now())) {
            throw new BadRequestAlertException("La date de paiement ne peut pas être future", "payment", "paiement.datefuture");
        }
        if (p.getNumPaiement() != null) {
            boolean pris = idExclu == null
                ? paymentRepository.existsByNumPaiement(p.getNumPaiement())
                : paymentRepository.existsByNumPaiementAndIdNot(p.getNumPaiement(), idExclu);
            if (pris) {
                throw new BadRequestAlertException(
                    "Ce numéro de paiement existe déjà",
                    "payment",
                    "paiement.numeroexistant",
                    Map.of("num", p.getNumPaiement())
                );
            }
        }
        if (p.getFacture() == null || p.getFacture().getId() == null) {
            return;
        }
        FactureEntity f = factureRepository
            .findById(p.getFacture().getId())
            .orElseThrow(() -> new BadRequestAlertException("Facture introuvable", "payment", "idnotfound"));
        if (f.getStatut() == StatutFacture.BROUILLON || f.getStatut() == StatutFacture.ANNULEE) {
            throw new BadRequestAlertException(
                "On ne paie qu'une facture émise",
                "payment",
                "paiement.facturenonemise",
                Map.of("statut", String.valueOf(f.getStatut()))
            );
        }
        if (p.getDatePaiement() != null && f.getDateFacture() != null && p.getDatePaiement().isBefore(f.getDateFacture())) {
            throw new BadRequestAlertException(
                "La date de paiement est antérieure à la facture",
                "payment",
                "paiement.dateavantfacture",
                Map.of("date", f.getDateFacture().toString())
            );
        }
        BigDecimal du = f.getMontantTTC() != null ? f.getMontantTTC() : f.getMontantTotal();
        BigDecimal dejaPaye = paymentRepository
            .findByFactureId(f.getId())
            .stream()
            .filter(x -> idExclu == null || !idExclu.equals(x.getId()))
            .map(PaymentEntity::getMontant)
            .filter(java.util.Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (du != null && dejaPaye.add(p.getMontant()).compareTo(du.add(new BigDecimal("0.01"))) > 0) {
            BigDecimal reste = du.subtract(dejaPaye).max(BigDecimal.ZERO);
            throw new BadRequestAlertException(
                "Le paiement dépasse le reste à payer (" + reste + ")",
                "payment",
                "paiement.depassement",
                Map.of("reste", reste.toPlainString())
            );
        }
    }

    private static String resume(PaymentEntity p) {
        return (
            p.getMontant() +
            " MRU le " +
            p.getDatePaiement() +
            " (" +
            p.getModePaiement() +
            ") — facture " +
            (p.getFacture() != null ? p.getFacture().getId() : "?")
        );
    }

    /**
     * Met à jour le statut de la facture d'après ses paiements : « Payée » dès que les paiements couvrent le montant TTC,
     * sinon « Émise » (paiement partiel ou aucun). Les factures annulées ou en brouillon ne sont pas modifiées.
     */
    private void actualiserStatutFacture(FactureEntity facture) {
        if (facture == null || facture.getId() == null) {
            return;
        }
        FactureEntity f = factureRepository.findById(facture.getId()).orElse(null);
        if (f == null || f.getStatut() == StatutFacture.ANNULEE || f.getStatut() == StatutFacture.BROUILLON) {
            return;
        }
        BigDecimal paye = paymentRepository
            .findByFactureId(f.getId())
            .stream()
            .map(PaymentEntity::getMontant)
            .filter(java.util.Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal du = f.getMontantTTC() != null ? f.getMontantTTC() : f.getMontantTotal();
        StatutFacture nouveau = du != null && paye.compareTo(du) >= 0 ? StatutFacture.PAYEE : StatutFacture.EMISE;
        if (
            f.getStatut() != nouveau &&
            (f.getStatut() == StatutFacture.EMISE || f.getStatut() == StatutFacture.PAYEE || f.getStatut() == StatutFacture.IMPAYEE)
        ) {
            f.setStatut(nouveau);
            factureRepository.save(f);
        }
    }
}
