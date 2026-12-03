package com.convention.service.impl;

import com.convention.domain.ClientEntity;
import com.convention.repository.ClientRepository;
import com.convention.repository.ConventionRepository;
import com.convention.repository.FactureRepository;
import com.convention.service.ClientService;
import com.convention.service.DataScopeService;
import com.convention.service.JournalAuditService;
import com.convention.service.dto.ClientDTO;
import com.convention.service.mapper.ClientMapper;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.convention.domain.ClientEntity}.
 */
@Service
@Transactional
public class ClientServiceImpl implements ClientService {

    private static final Logger LOG = LoggerFactory.getLogger(ClientServiceImpl.class);

    private final ClientRepository clientRepository;

    private final ClientMapper clientMapper;

    private final DataScopeService dataScopeService;
    private final JournalAuditService journal;
    private final ConventionRepository conventionRepository;
    private final FactureRepository factureRepository;

    public ClientServiceImpl(
        ClientRepository clientRepository,
        ClientMapper clientMapper,
        DataScopeService dataScopeService,
        JournalAuditService journal,
        ConventionRepository conventionRepository,
        FactureRepository factureRepository
    ) {
        this.dataScopeService = dataScopeService;
        this.journal = journal;
        this.conventionRepository = conventionRepository;
        this.factureRepository = factureRepository;
        this.clientRepository = clientRepository;
        this.clientMapper = clientMapper;
    }

    @Override
    public ClientDTO save(ClientDTO clientDTO) {
        LOG.debug("Request to save Client : {}", clientDTO);
        verifierAgent();
        ClientEntity clientEntity = clientMapper.toEntity(clientDTO);
        clientEntity = clientRepository.save(clientEntity);
        journal.tracer("PARTENAIRE", clientEntity.getId(), clientEntity.getNomClient(), "CREATION", resume(clientEntity));
        return clientMapper.toDto(clientEntity);
    }

    @Override
    public ClientDTO update(ClientDTO clientDTO) {
        LOG.debug("Request to update Client : {}", clientDTO);
        verifierAgent();
        String avant = clientRepository.findById(clientDTO.getId()).map(ClientServiceImpl::resume).orElse("?");
        ClientEntity clientEntity = clientMapper.toEntity(clientDTO);
        clientEntity = clientRepository.save(clientEntity);
        journal.tracer(
            "PARTENAIRE",
            clientEntity.getId(),
            clientEntity.getNomClient(),
            "MODIFICATION",
            "Avant : " + avant + " | Après : " + resume(clientEntity)
        );
        return clientMapper.toDto(clientEntity);
    }

    @Override
    public Optional<ClientDTO> partialUpdate(ClientDTO clientDTO) {
        LOG.debug("Request to partially update Client : {}", clientDTO);
        verifierAgent();

        return clientRepository
            .findById(clientDTO.getId())
            .map(existingClient -> {
                String avant = resume(existingClient);
                clientMapper.partialUpdate(existingClient, clientDTO);
                journal.tracer(
                    "PARTENAIRE",
                    existingClient.getId(),
                    existingClient.getNomClient(),
                    "MODIFICATION",
                    "Avant : " + avant + " | Après : " + resume(existingClient)
                );

                return existingClient;
            })
            .map(clientRepository::save)
            .map(clientMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClientDTO> findOne(Long id) {
        LOG.debug("Request to get Client : {}", id);
        return clientRepository.findById(id).map(clientMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete Client : {}", id);
        if (!dataScopeService.estDirection()) {
            throw new BadRequestAlertException("Seule la Direction supprime un partenaire", "client", "partenaire.directionseule");
        }
        if (conventionRepository.existsByClientId(id) || factureRepository.existsByClientId(id)) {
            throw new BadRequestAlertException(
                "Ce partenaire a des conventions ou des factures : il ne peut pas être supprimé",
                "client",
                "partenaire.utilise"
            );
        }
        clientRepository.findById(id).ifPresent(c -> journal.tracer("PARTENAIRE", id, c.getNomClient(), "SUPPRESSION", resume(c)));
        clientRepository.deleteById(id);
    }

    /** Données de référence : saisies par un agent rattaché à une unité, pas par le compte technique. */
    private void verifierAgent() {
        if (dataScopeService.niveauCourant().isEmpty()) {
            throw new BadRequestAlertException(
                "Les partenaires sont enregistrés par un agent rattaché à une unité",
                "client",
                "partenaire.agentseul"
            );
        }
    }

    private static String resume(ClientEntity c) {
        return c.getNomClient() + " — catégorie " + c.getCategorieClient();
    }
}
