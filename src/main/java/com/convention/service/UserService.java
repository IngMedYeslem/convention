package com.convention.service;

import com.convention.config.Constants;
import com.convention.domain.Authority;
import com.convention.domain.UserEntity;
import com.convention.repository.AuthorityRepository;
import com.convention.repository.UniteOrganisationnelleRepository;
import com.convention.repository.UserRepository;
import com.convention.security.AuthoritiesConstants;
import com.convention.security.SecurityUtils;
import com.convention.service.dto.AdminUserDTO;
import com.convention.service.dto.UserDTO;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.security.RandomUtil;

/**
 * Service class for managing users.
 */
@Service
@Transactional
public class UserService {

    private static final Logger LOG = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final AuthorityRepository authorityRepository;

    private final CacheManager cacheManager;

    private final UniteOrganisationnelleRepository uniteOrganisationnelleRepository;
    private final JournalAuditService journal;

    /**
     * Séparation des comptes : un compte administrateur (technique) n'est rattaché à aucune unité,
     * et un compte rattaché à une unité (métier) n'a pas le rôle administrateur.
     */
    private static void verifierSeparationComptes(AdminUserDTO dto) {
        boolean admin = dto.getAuthorities() != null && dto.getAuthorities().contains(com.convention.security.AuthoritiesConstants.ADMIN);
        if (admin && dto.getUniteOrgId() != null) {
            throw new com.convention.web.rest.errors.BadRequestAlertException(
                "Un compte administrateur ne peut pas être rattaché à une unité : créez un compte personnel distinct",
                "userManagement",
                "utilisateur.adminsansunite"
            );
        }
    }

    private static String resume(UserEntity u) {
        return (
            u.getLogin() +
            " — " +
            u.getFirstName() +
            " " +
            u.getLastName() +
            " — unité " +
            (u.getUniteOrg() != null ? u.getUniteOrg().getNom() : "aucune") +
            " — rôles " +
            u.getAuthorities().stream().map(Authority::getName).sorted().toList() +
            " — actif " +
            u.isActivated()
        );
    }

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthorityRepository authorityRepository,
        CacheManager cacheManager,
        UniteOrganisationnelleRepository uniteOrganisationnelleRepository,
        @org.springframework.context.annotation.Lazy JournalAuditService journal
    ) {
        this.journal = journal;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authorityRepository = authorityRepository;
        this.cacheManager = cacheManager;
        this.uniteOrganisationnelleRepository = uniteOrganisationnelleRepository;
    }

    public Optional<UserEntity> activateRegistration(String key) {
        LOG.debug("Activating user for activation key {}", key);
        return userRepository
            .findOneByActivationKey(key)
            .map(user -> {
                // activate given user for the registration key.
                user.setActivated(true);
                user.setActivationKey(null);
                this.clearUserCaches(user);
                LOG.debug("Activated user: {}", user);
                return user;
            });
    }

    public UserEntity registerUser(AdminUserDTO userDTO, String password) {
        userRepository
            .findOneByLogin(userDTO.getLogin().toLowerCase())
            .ifPresent(existingUser -> {
                boolean removed = removeNonActivatedUser(existingUser);
                if (!removed) {
                    throw new UsernameAlreadyUsedException();
                }
            });
        UserEntity newUser = new UserEntity();
        String encryptedPassword = passwordEncoder.encode(password);
        newUser.setLogin(userDTO.getLogin().toLowerCase());
        // new user gets initially a generated password
        newUser.setPassword(encryptedPassword);
        newUser.setFirstName(userDTO.getFirstName());
        newUser.setLastName(userDTO.getLastName());
        newUser.setImageUrl(userDTO.getImageUrl());
        newUser.setLangKey(userDTO.getLangKey());
        // new user is not active: an administrator must activate the account
        newUser.setActivated(false);
        Set<Authority> authorities = new HashSet<>();
        authorityRepository.findById(AuthoritiesConstants.USER).ifPresent(authorities::add);
        newUser.setAuthorities(authorities);
        userRepository.save(newUser);
        this.clearUserCaches(newUser);
        LOG.debug("Created Information for User: {}", newUser);
        return newUser;
    }

    private boolean removeNonActivatedUser(UserEntity existingUser) {
        if (existingUser.isActivated()) {
            return false;
        }
        userRepository.delete(existingUser);
        userRepository.flush();
        this.clearUserCaches(existingUser);
        return true;
    }

    public UserEntity createUser(AdminUserDTO userDTO) {
        verifierSeparationComptes(userDTO);
        UserEntity user = new UserEntity();
        user.setLogin(userDTO.getLogin().toLowerCase());
        user.setFirstName(userDTO.getFirstName());
        user.setLastName(userDTO.getLastName());
        user.setImageUrl(userDTO.getImageUrl());
        if (userDTO.getLangKey() == null) {
            user.setLangKey(Constants.DEFAULT_LANGUAGE); // default language
        } else {
            user.setLangKey(userDTO.getLangKey());
        }
        String encryptedPassword = passwordEncoder.encode(RandomUtil.generatePassword());
        user.setPassword(encryptedPassword);
        user.setResetKey(RandomUtil.generateResetKey());
        user.setResetDate(Instant.now());
        user.setActivated(true);
        user.setDoitChangerMotDePasse(true);
        if (userDTO.getAuthorities() != null) {
            Set<Authority> authorities = userDTO
                .getAuthorities()
                .stream()
                .map(authorityRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toSet());
            user.setAuthorities(authorities);
        }
        if (userDTO.getUniteOrgId() != null) {
            uniteOrganisationnelleRepository.findById(userDTO.getUniteOrgId()).ifPresent(user::setUniteOrg);
        }
        userRepository.save(user);
        this.clearUserCaches(user);
        journal.tracer("UTILISATEUR", user.getId(), user.getLogin(), "CREATION", resume(user));
        LOG.debug("Created Information for User: {}", user);
        return user;
    }

    /**
     * Reset a user's password to a new randomly generated one, for admin use when the
     * user has no email registered (so the self-service reset link cannot be sent).
     *
     * @param login the login of the user.
     * @return the new plaintext password, to be communicated to the user by the admin.
     */
    public Optional<String> resetPasswordAsAdmin(String login) {
        // mot de passe provisoire aléatoire, à changer à la prochaine connexion (jamais écrit dans le journal)
        String newPassword = PolitiqueMotDePasse.provisoire();
        return userRepository
            .findOneByLogin(login.toLowerCase())
            .map(user -> {
                user.setPassword(passwordEncoder.encode(newPassword));
                user.setDoitChangerMotDePasse(true);
                userRepository.save(user);
                this.clearUserCaches(user);
                journal.tracer("UTILISATEUR", user.getId(), user.getLogin(), "REINITIALISATION_MDP", "Mot de passe provisoire attribué");
                LOG.debug("Reset password for User: {}", user);
                return newPassword;
            });
    }

    /**
     * Update all information for a specific user, and return the modified user.
     *
     * @param userDTO user to update.
     * @return updated user.
     */
    public Optional<AdminUserDTO> updateUser(AdminUserDTO userDTO) {
        verifierSeparationComptes(userDTO);
        return Optional.of(userRepository.findById(userDTO.getId()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .map(user -> {
                this.clearUserCaches(user);
                String avant = resume(user);
                user.setLogin(userDTO.getLogin().toLowerCase());
                user.setFirstName(userDTO.getFirstName());
                user.setLastName(userDTO.getLastName());
                user.setImageUrl(userDTO.getImageUrl());
                user.setActivated(userDTO.isActivated());
                user.setLangKey(userDTO.getLangKey());
                Set<Authority> managedAuthorities = user.getAuthorities();
                managedAuthorities.clear();
                userDTO
                    .getAuthorities()
                    .stream()
                    .map(authorityRepository::findById)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .forEach(managedAuthorities::add);
                if (userDTO.getUniteOrgId() != null) {
                    uniteOrganisationnelleRepository.findById(userDTO.getUniteOrgId()).ifPresent(user::setUniteOrg);
                } else {
                    user.setUniteOrg(null);
                }
                userRepository.save(user);
                this.clearUserCaches(user);
                journal.tracer(
                    "UTILISATEUR",
                    user.getId(),
                    user.getLogin(),
                    "MODIFICATION",
                    "Avant : " + avant + " | Après : " + resume(user)
                );
                LOG.debug("Changed Information for User: {}", user);
                return user;
            })
            .map(AdminUserDTO::new);
    }

    public void deleteUser(String login) {
        userRepository
            .findOneByLogin(login)
            .ifPresent(user -> {
                journal.tracer("UTILISATEUR", user.getId(), user.getLogin(), "SUPPRESSION", resume(user));
                userRepository.delete(user);
                this.clearUserCaches(user);
                LOG.debug("Deleted User: {}", user);
            });
    }

    /**
     * Update basic information (first name, last name, language) for the current user.
     *
     * @param firstName first name of user.
     * @param lastName  last name of user.
     * @param langKey   language key.
     * @param imageUrl  image URL of user.
     */
    public void updateUser(String firstName, String lastName, String langKey, String imageUrl) {
        SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .ifPresent(user -> {
                user.setFirstName(firstName);
                user.setLastName(lastName);
                user.setLangKey(langKey);
                user.setImageUrl(imageUrl);
                userRepository.save(user);
                this.clearUserCaches(user);
                LOG.debug("Changed Information for User: {}", user);
            });
    }

    @Transactional
    public void changePassword(String currentClearTextPassword, String newPassword) {
        SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .ifPresent(user -> {
                String currentEncryptedPassword = user.getPassword();
                if (!passwordEncoder.matches(currentClearTextPassword, currentEncryptedPassword)) {
                    throw new InvalidPasswordException();
                }
                PolitiqueMotDePasse.verifier(newPassword, user.getLogin());
                if (passwordEncoder.matches(newPassword, currentEncryptedPassword)) {
                    throw new com.convention.web.rest.errors.BadRequestAlertException(
                        "Le nouveau mot de passe doit être différent de l'actuel",
                        "compte",
                        "motdepasse.identique"
                    );
                }
                String encryptedPassword = passwordEncoder.encode(newPassword);
                user.setPassword(encryptedPassword);
                user.setDoitChangerMotDePasse(false);
                this.clearUserCaches(user);
                journal.tracer("UTILISATEUR", user.getId(), user.getLogin(), "CHANGEMENT_MDP", null);
                LOG.debug("Changed password for User: {}", user);
            });
    }

    @Transactional(readOnly = true)
    public Page<AdminUserDTO> getAllManagedUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(AdminUserDTO::new);
    }

    @Transactional(readOnly = true)
    public Page<UserDTO> getAllPublicUsers(Pageable pageable) {
        return userRepository.findAllByIdNotNullAndActivatedIsTrue(pageable).map(UserDTO::new);
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> getUserWithAuthoritiesByLogin(String login) {
        return userRepository.findOneWithAuthoritiesByLogin(login);
    }

    @Transactional(readOnly = true)
    public Optional<UserEntity> getUserWithAuthorities() {
        return SecurityUtils.getCurrentUserLogin().flatMap(userRepository::findOneWithAuthoritiesByLogin);
    }

    /**
     * Not activated users should be automatically deleted after 3 days.
     * <p>
     * This is scheduled to get fired every day, at 01:00 (am).
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void removeNotActivatedUsers() {
        userRepository
            .findAllByActivatedIsFalseAndActivationKeyIsNotNullAndCreatedDateBefore(Instant.now().minus(3, ChronoUnit.DAYS))
            .forEach(user -> {
                LOG.debug("Deleting not activated user {}", user.getLogin());
                userRepository.delete(user);
                this.clearUserCaches(user);
            });
    }

    /**
     * Gets a list of all the authorities.
     * @return a list of all the authorities.
     */
    @Transactional(readOnly = true)
    public List<String> getAuthorities() {
        return authorityRepository.findAll().stream().map(Authority::getName).toList();
    }

    private void clearUserCaches(UserEntity user) {
        Objects.requireNonNull(cacheManager.getCache(UserRepository.USERS_BY_LOGIN_CACHE)).evictIfPresent(user.getLogin());
    }
}
