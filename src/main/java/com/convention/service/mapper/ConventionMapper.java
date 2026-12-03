package com.convention.service.mapper;

import com.convention.domain.ClientEntity;
import com.convention.domain.ConventionEntity;
import com.convention.service.dto.ClientDTO;
import com.convention.service.dto.ConventionDTO;
import org.mapstruct.*;

@Mapper(componentModel = "spring")
public interface ConventionMapper extends EntityMapper<ConventionDTO, ConventionEntity> {
    @Mapping(target = "client", source = "client", qualifiedByName = "clientId")
    @Mapping(target = "createdByUniteId", source = "createdByUnite.id")
    @Mapping(target = "createdByUniteNom", source = "createdByUnite.nom")
    @Mapping(target = "categorieConvention", source = "categorieConvention")
    @Mapping(target = "montantInitial", source = "montantInitial")
    @Mapping(target = "montantASignature", source = "montantASignature")
    @Mapping(target = "montantALivraison", source = "montantALivraison")
    @Mapping(target = "montantSupplementSignature", source = "montantSupplementSignature")
    @Mapping(target = "libelleSupplementSignature", source = "libelleSupplementSignature")
    @Mapping(target = "montantSupplementLivraison", source = "montantSupplementLivraison")
    @Mapping(target = "libelleSupplementLivraison", source = "libelleSupplementLivraison")
    @Mapping(target = "dateLivraisonService", source = "dateLivraisonService")
    @Mapping(target = "prixUnitaireBase", source = "prixUnitaireBase")
    @Mapping(target = "seuilUnites", source = "seuilUnites")
    @Mapping(target = "prixUnitaireReduit", source = "prixUnitaireReduit")
    @Mapping(target = "montantMensuelBanque", source = "montantMensuelBanque")
    @Mapping(target = "sousTypeMinistere", source = "sousTypeMinistere")
    @Mapping(target = "baseAnnuelle", source = "baseAnnuelle")
    @Mapping(target = "montantAnnuelFixe", source = "montantAnnuelFixe")
    @Mapping(target = "nombreUnitesAnnuel", source = "nombreUnitesAnnuel")
    @Mapping(target = "prixUnitaireMinistere", source = "prixUnitaireMinistere")
    ConventionDTO toDto(ConventionEntity s);

    @Mapping(target = "client", ignore = true)
    @Mapping(target = "createdByUnite", ignore = true)
    ConventionEntity toEntity(ConventionDTO dto);

    @Override
    @Named("partialUpdate")
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "client", ignore = true)
    @Mapping(target = "createdByUnite", ignore = true)
    void partialUpdate(@MappingTarget ConventionEntity entity, ConventionDTO dto);

    @Named("clientId")
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "id", source = "id")
    @Mapping(target = "nomClient", source = "nomClient")
    ClientDTO toDtoClientId(ClientEntity clientEntity);
}
