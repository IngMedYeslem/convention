package com.convention.service.impl;

import com.convention.domain.DetailFactureEntity;
import com.convention.repository.DetailFactureRepository;
import com.convention.repository.FactureRepository;
import com.convention.service.DataScopeService;
import com.convention.service.DetailFactureService;
import com.convention.service.dto.DetailFactureDTO;
import com.convention.service.mapper.DetailFactureMapper;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.convention.domain.DetailFactureEntity}.
 */
@Service
@Transactional
public class DetailFactureServiceImpl implements DetailFactureService {

    private static final Logger LOG = LoggerFactory.getLogger(DetailFactureServiceImpl.class);

    private final DetailFactureRepository detailFactureRepository;
    private final FactureRepository factureRepository;
    private final DetailFactureMapper detailFactureMapper;
    private final DataScopeService dataScopeService;

    public DetailFactureServiceImpl(
        DetailFactureRepository detailFactureRepository,
        FactureRepository factureRepository,
        DetailFactureMapper detailFactureMapper,
        DataScopeService dataScopeService
    ) {
        this.dataScopeService = dataScopeService;
        this.detailFactureRepository = detailFactureRepository;
        this.factureRepository = factureRepository;
        this.detailFactureMapper = detailFactureMapper;
    }

    @Override
    public DetailFactureDTO save(DetailFactureDTO detailFactureDTO) {
        LOG.debug("Request to save DetailFacture : {}", detailFactureDTO);
        verifierDirection();
        verifierBrouillon(detailFactureDTO.getFacture() != null ? detailFactureDTO.getFacture().getId() : null);
        DetailFactureEntity detailFactureEntity = detailFactureMapper.toEntity(detailFactureDTO);
        if (detailFactureDTO.getFacture() != null && detailFactureDTO.getFacture().getId() != null) {
            detailFactureEntity.setFacture(factureRepository.getReferenceById(detailFactureDTO.getFacture().getId()));
        }
        detailFactureEntity = detailFactureRepository.save(detailFactureEntity);
        return detailFactureMapper.toDto(detailFactureEntity);
    }

    @Override
    public DetailFactureDTO update(DetailFactureDTO detailFactureDTO) {
        LOG.debug("Request to update DetailFacture : {}", detailFactureDTO);
        verifierDirection();
        detailFactureRepository
            .findById(detailFactureDTO.getId())
            .ifPresent(d -> verifierBrouillon(d.getFacture() != null ? d.getFacture().getId() : null));
        verifierBrouillon(detailFactureDTO.getFacture() != null ? detailFactureDTO.getFacture().getId() : null);
        DetailFactureEntity detailFactureEntity = detailFactureMapper.toEntity(detailFactureDTO);
        if (detailFactureDTO.getFacture() != null && detailFactureDTO.getFacture().getId() != null) {
            detailFactureEntity.setFacture(factureRepository.getReferenceById(detailFactureDTO.getFacture().getId()));
        }
        detailFactureEntity = detailFactureRepository.save(detailFactureEntity);
        return detailFactureMapper.toDto(detailFactureEntity);
    }

    @Override
    public Optional<DetailFactureDTO> partialUpdate(DetailFactureDTO detailFactureDTO) {
        LOG.debug("Request to partially update DetailFacture : {}", detailFactureDTO);
        verifierDirection();

        return detailFactureRepository
            .findById(detailFactureDTO.getId())
            .map(existingDetailFacture -> {
                verifierBrouillon(existingDetailFacture.getFacture() != null ? existingDetailFacture.getFacture().getId() : null);
                detailFactureMapper.partialUpdate(existingDetailFacture, detailFactureDTO);

                return existingDetailFacture;
            })
            .map(detailFactureRepository::save)
            .map(detailFactureMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DetailFactureDTO> findAll(Pageable pageable) {
        LOG.debug("Request to get all DetailFactures");
        return detailFactureRepository.findAll(pageable).map(detailFactureMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DetailFactureDTO> findOne(Long id) {
        LOG.debug("Request to get DetailFacture : {}", id);
        return detailFactureRepository.findById(id).map(detailFactureMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetailFactureDTO> findByFactureId(Long factureId) {
        LOG.debug("Request to get DetailFactures for facture : {}", factureId);
        return detailFactureRepository.findByFactureId(factureId).stream().map(detailFactureMapper::toDto).toList();
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete DetailFacture : {}", id);
        verifierDirection();
        detailFactureRepository.findById(id).ifPresent(d -> verifierBrouillon(d.getFacture() != null ? d.getFacture().getId() : null));
        detailFactureRepository.deleteById(id);
    }

    /** Les lignes d'une facture émise sont figées : seules celles d'un brouillon se modifient. */
    private void verifierBrouillon(Long factureId) {
        if (factureId == null) {
            return;
        }
        factureRepository
            .findById(factureId)
            .filter(f -> f.getStatut() != com.convention.domain.enumeration.StatutFacture.BROUILLON)
            .ifPresent(f -> {
                throw new com.convention.web.rest.errors.BadRequestAlertException(
                    "Les lignes d'une facture émise ne se modifient pas",
                    "facture",
                    "facture.lignesverrouillees"
                );
            });
    }

    /** Les lignes d'une facture ne se modifient à la main que par la Direction (les factures générées ont leurs lignes calculées). */
    private void verifierDirection() {
        if (!dataScopeService.estDirection()) {
            throw new com.convention.web.rest.errors.BadRequestAlertException(
                "Seule la Direction peut saisir, modifier ou supprimer une facture à la main",
                "facture",
                "manuelle.directionseule"
            );
        }
    }
}
