package com.convention.service.impl;

import com.convention.domain.DetailConventionEntity;
import com.convention.domain.enumeration.NiveauHierarchique;
import com.convention.repository.ConventionRepository;
import com.convention.repository.DetailConventionRepository;
import com.convention.service.DataScopeService;
import com.convention.service.DetailConventionService;
import com.convention.service.dto.DetailConventionDTO;
import com.convention.service.mapper.DetailConventionMapper;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.convention.domain.DetailConventionEntity}.
 */
@Service
@Transactional
public class DetailConventionServiceImpl implements DetailConventionService {

    private static final Logger LOG = LoggerFactory.getLogger(DetailConventionServiceImpl.class);

    private final DetailConventionRepository detailConventionRepository;
    private final ConventionRepository conventionRepository;
    private final DetailConventionMapper detailConventionMapper;
    private final DataScopeService dataScopeService;

    /** Les lignes d'une convention suivent les droits de la convention : service de l'unité créatrice. */
    private void verifierConvention(Long conventionId) {
        if (conventionId == null) {
            return;
        }
        dataScopeService.verifierNiveau(
            NiveauHierarchique.SERVICE,
            "workflow.modificationservice",
            "Seul le service modifie les conventions"
        );
        conventionRepository.findById(conventionId).ifPresent(dataScopeService::verifierPerimetre);
    }

    public DetailConventionServiceImpl(
        DetailConventionRepository detailConventionRepository,
        ConventionRepository conventionRepository,
        DetailConventionMapper detailConventionMapper,
        DataScopeService dataScopeService
    ) {
        this.dataScopeService = dataScopeService;
        this.detailConventionRepository = detailConventionRepository;
        this.conventionRepository = conventionRepository;
        this.detailConventionMapper = detailConventionMapper;
    }

    @Override
    public DetailConventionDTO save(DetailConventionDTO detailConventionDTO) {
        LOG.debug("Request to save DetailConvention : {}", detailConventionDTO);
        verifierConvention(detailConventionDTO.getConvention() != null ? detailConventionDTO.getConvention().getId() : null);
        DetailConventionEntity detailConventionEntity = detailConventionMapper.toEntity(detailConventionDTO);
        if (detailConventionDTO.getConvention() != null && detailConventionDTO.getConvention().getId() != null) {
            detailConventionEntity.setConvention(conventionRepository.getReferenceById(detailConventionDTO.getConvention().getId()));
        }
        detailConventionEntity = detailConventionRepository.save(detailConventionEntity);
        return detailConventionMapper.toDto(detailConventionEntity);
    }

    @Override
    public DetailConventionDTO update(DetailConventionDTO detailConventionDTO) {
        LOG.debug("Request to update DetailConvention : {}", detailConventionDTO);
        verifierConvention(detailConventionDTO.getConvention() != null ? detailConventionDTO.getConvention().getId() : null);
        DetailConventionEntity detailConventionEntity = detailConventionMapper.toEntity(detailConventionDTO);
        if (detailConventionDTO.getConvention() != null && detailConventionDTO.getConvention().getId() != null) {
            detailConventionEntity.setConvention(conventionRepository.getReferenceById(detailConventionDTO.getConvention().getId()));
        }
        detailConventionEntity = detailConventionRepository.save(detailConventionEntity);
        return detailConventionMapper.toDto(detailConventionEntity);
    }

    @Override
    public Optional<DetailConventionDTO> partialUpdate(DetailConventionDTO detailConventionDTO) {
        LOG.debug("Request to partially update DetailConvention : {}", detailConventionDTO);

        return detailConventionRepository
            .findById(detailConventionDTO.getId())
            .map(existingDetailConvention -> {
                verifierConvention(
                    existingDetailConvention.getConvention() != null ? existingDetailConvention.getConvention().getId() : null
                );
                detailConventionMapper.partialUpdate(existingDetailConvention, detailConventionDTO);

                return existingDetailConvention;
            })
            .map(detailConventionRepository::save)
            .map(detailConventionMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DetailConventionDTO> findAll(Pageable pageable) {
        LOG.debug("Request to get all DetailConventions");
        return detailConventionRepository.findAll(pageable).map(detailConventionMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetailConventionDTO> findByConventionId(Long conventionId) {
        LOG.debug("Request to get DetailConventions for convention : {}", conventionId);
        return detailConventionRepository.findByConventionId(conventionId).stream().map(detailConventionMapper::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DetailConventionDTO> findOne(Long id) {
        LOG.debug("Request to get DetailConvention : {}", id);
        return detailConventionRepository.findById(id).map(detailConventionMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete DetailConvention : {}", id);
        detailConventionRepository
            .findById(id)
            .ifPresent(d -> verifierConvention(d.getConvention() != null ? d.getConvention().getId() : null));
        detailConventionRepository.deleteById(id);
    }
}
