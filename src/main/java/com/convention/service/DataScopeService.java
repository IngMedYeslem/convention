package com.convention.service;

import com.convention.domain.ConventionEntity;
import com.convention.domain.UniteOrganisationnelleEntity;
import com.convention.domain.enumeration.NiveauHierarchique;
import com.convention.repository.UserRepository;
import com.convention.security.AuthoritiesConstants;
import com.convention.security.SecurityUtils;
import com.convention.web.rest.errors.BadRequestAlertException;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * Provides data-scoping helpers so each REST resource applies the same
 * SERVICE / DEPARTEMENT / DIRECTION isolation without duplicating logic.
 */
@Service
public class DataScopeService {

    private final UserRepository userRepository;

    public DataScopeService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Returns a scoped page, or {@code null} if the current user has no unit
     * restriction (DIRECTION or admin → caller should use the default query).
     *
     * @param pageable      the pagination info
     * @param serviceScope  query for SERVICE  (uniteId, pageable) → Page
     * @param deptScope     query for DEPARTEMENT (parentId, pageable) → Page
     */
    public <T> Page<T> scopedPage(
        Pageable pageable,
        BiFunction<Long, Pageable, Page<T>> serviceScope,
        BiFunction<Long, Pageable, Page<T>> deptScope
    ) {
        return SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .filter(u -> u.getUniteOrg() != null)
            .map(u -> {
                NiveauHierarchique niveau = u.getUniteOrg().getNiveau();
                if (niveau == NiveauHierarchique.SERVICE) {
                    return serviceScope.apply(u.getUniteOrg().getId(), pageable);
                }
                if (niveau == NiveauHierarchique.DEPARTEMENT) {
                    return deptScope.apply(u.getUniteOrg().getId(), pageable);
                }
                return (Page<T>) null; // DIRECTION → no restriction
            })
            .orElse(null); // no unit → no restriction
    }

    /** Convenience overload that accepts a fallback and always returns a page. */
    public <T> Page<T> scopedPage(
        Pageable pageable,
        BiFunction<Long, Pageable, Page<T>> serviceScope,
        BiFunction<Long, Pageable, Page<T>> deptScope,
        Function<Pageable, Page<T>> globalScope
    ) {
        Page<T> scoped = scopedPage(pageable, serviceScope, deptScope);
        return scoped != null ? scoped : globalScope.apply(pageable);
    }

    /** Niveau hiérarchique de l'unité de l'utilisateur connecté (vide s'il n'est rattaché à aucune unité). */
    public Optional<NiveauHierarchique> niveauCourant() {
        return SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .filter(u -> u.getUniteOrg() != null)
            .map(u -> u.getUniteOrg().getNiveau());
    }

    /**
     * Vrai pour un utilisateur rattaché à une unité de niveau Direction.
     * L'administrateur technique non rattaché n'a pas ces droits métier (séparation des tâches).
     */
    public boolean estDirection() {
        return niveauCourant().filter(n -> n == NiveauHierarchique.DIRECTION).isPresent();
    }

    public boolean estAdmin() {
        return SecurityUtils.hasCurrentUserThisAuthority(AuthoritiesConstants.ADMIN);
    }

    /** Unité organisationnelle de l'utilisateur connecté. */
    public Optional<UniteOrganisationnelleEntity> uniteCourante() {
        return SecurityUtils.getCurrentUserLogin().flatMap(userRepository::findOneByLogin).map(u -> u.getUniteOrg());
    }

    /** Refuse l'action si l'utilisateur n'est pas du niveau attendu. */
    public void verifierNiveau(NiveauHierarchique attendu, String cle, String message) {
        if (niveauCourant().filter(n -> n == attendu).isEmpty()) {
            throw new BadRequestAlertException(message, "convention", cle, Map.of("niveau", attendu.name()));
        }
    }

    /**
     * La convention est-elle dans le périmètre de l'utilisateur ?
     * Service : créée par son unité ; Département : par lui ou l'une de ses unités ; Direction : toutes.
     */
    public boolean dansPerimetre(ConventionEntity c) {
        Optional<UniteOrganisationnelleEntity> unite = uniteCourante();
        if (unite.isEmpty()) {
            return false;
        }
        UniteOrganisationnelleEntity u = unite.orElseThrow();
        UniteOrganisationnelleEntity createur = c.getCreatedByUnite();
        return switch (u.getNiveau()) {
            case DIRECTION -> true;
            case SERVICE -> createur != null && u.getId().equals(createur.getId());
            case DEPARTEMENT -> createur != null &&
            (u.getId().equals(createur.getId()) || (createur.getParent() != null && u.getId().equals(createur.getParent().getId())));
        };
    }

    public void verifierPerimetre(ConventionEntity c) {
        if (!dansPerimetre(c)) {
            throw new BadRequestAlertException(
                "La convention N° " + c.getNumConvention() + " n'appartient pas à votre périmètre",
                "convention",
                "workflow.horsperimetre",
                Map.of("num", String.valueOf(c.getNumConvention()))
            );
        }
    }
}
