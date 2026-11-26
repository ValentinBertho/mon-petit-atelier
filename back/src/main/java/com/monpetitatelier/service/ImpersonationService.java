package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.AuthResponse;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClientRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import com.monpetitatelier.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Sessions « voir en tant que » : un administrateur plateforme observe l'application avec les yeux
 * d'un utilisateur, pour reproduire un bug qu'on lui décrit au téléphone.
 *
 * <p>Trois invariants portent la sûreté de la fonctionnalité :
 *
 * <ol>
 *   <li><strong>On n'usurpe jamais un ADMIN.</strong> Sans cette règle, un admin dont le compte est
 *       compromis peut rebondir sur un autre compte admin et brouiller la piste d'audit.</li>
 *   <li><strong>Le jeton est court et non renouvelable.</strong> Aucun refresh token n'est émis, et
 *       {@code /auth/refresh} n'accepte que les jetons de type refresh : une session oubliée
 *       s'éteint d'elle-même.</li>
 *   <li><strong>Le retour repasse par le serveur.</strong> Le jeton d'origine de l'admin n'est pas
 *       conservé côté navigateur ; à la sortie, on ré-émet un jeton après avoir revérifié que
 *       l'acteur existe toujours, est actif et est toujours ADMIN.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImpersonationService {

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final GarageModuleService garageModuleService;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogService auditLogService;

    /**
     * Ouvre une session d'usurpation sur {@code targetUserId} au nom de {@code actor}.
     *
     * @throws BadRequestException si la cible est un ADMIN, est désactivée, ou est l'acteur lui-même
     */
    @Transactional(readOnly = true)
    public AuthResponse impersonate(UUID targetUserId, User actor) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", targetUserId));

        if (target.getRole() == UserRole.ADMIN) {
            throw new BadRequestException(
                    "Impossible d'usurper un compte administrateur plateforme : cela permettrait "
                    + "de rebondir d'un admin à l'autre et de diluer la traçabilité.");
        }
        if (target.getId().equals(actor.getId())) {
            throw new BadRequestException("Vous êtes déjà connecté avec ce compte.");
        }
        if (!target.isEnabled()) {
            throw new BadRequestException(
                    "Ce compte est désactivé. Réactivez-le avant de l'observer, sinon la session "
                    + "ne refléterait pas ce que vit l'utilisateur.");
        }

        String token = jwtTokenProvider.generateImpersonationToken(
                UserPrincipal.create(target), actor.getEmail());

        auditLogService.log(actor.getId(), actor.getEmail(),
                "ADMIN:IMPERSONATE_START", "User", target.getId().toString(),
                "Cible : " + target.getEmail() + " (" + target.getRole().name() + ")"
                        + (target.getGarage() != null ? " — garage " + target.getGarage().getName() : ""));

        log.warn("[IMPERSONATION] {} ouvre une session en tant que {} ({})",
                actor.getEmail(), target.getEmail(), target.getRole());

        return AuthResponse.builder()
                .token(token)
                .email(target.getEmail())
                .userId(target.getId())
                .firstName(target.getFirstName())
                .lastName(target.getLastName())
                .role(target.getRole().name())
                .garageId(target.getGarage() != null ? target.getGarage().getId() : null)
                .clientId(resolveClientId(target))
                .activeModules(resolveActiveModules(target))
                .garageType(target.getGarage() != null && target.getGarage().getGarageType() != null
                        ? target.getGarage().getGarageType().name() : null)
                .impersonatedBy(actor.getEmail())
                .impersonationExpiresAt(System.currentTimeMillis() + jwtTokenProvider.getImpersonationExpirationMs())
                .build();
    }

    /**
     * Referme une session d'usurpation et rend la main à l'administrateur.
     *
     * <p>L'acteur est revalidé ici et pas seulement au démarrage : entre-temps son compte a pu être
     * désactivé ou rétrogradé, et le jeton d'usurpation ne doit pas servir de porte dérobée pour
     * récupérer un jeton admin frais.
     */
    @Transactional(readOnly = true)
    public AuthResponse stopImpersonation(String actorEmail, String targetEmail) {
        User actor = userRepository.findByEmail(actorEmail)
                .orElseThrow(() -> new BadRequestException("Compte administrateur introuvable."));

        if (actor.getRole() != UserRole.ADMIN || !actor.isEnabled()) {
            throw new BadRequestException(
                    "Votre compte n'a plus les droits d'administration. Reconnectez-vous.");
        }

        UserPrincipal principal = UserPrincipal.create(actor);
        String token = jwtTokenProvider.generateToken(principal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        auditLogService.log(actor.getId(), actor.getEmail(),
                "ADMIN:IMPERSONATE_STOP", "User", null,
                "Fin de session sur : " + targetEmail);

        log.info("[IMPERSONATION] {} referme sa session en tant que {}", actorEmail, targetEmail);

        return AuthResponse.builder()
                .token(token)
                .refreshToken(refreshToken)
                .email(actor.getEmail())
                .userId(actor.getId())
                .firstName(actor.getFirstName())
                .lastName(actor.getLastName())
                .role(actor.getRole().name())
                .garageId(actor.getGarage() != null ? actor.getGarage().getId() : null)
                .activeModules(resolveActiveModules(actor))
                .garageType(actor.getGarage() != null && actor.getGarage().getGarageType() != null
                        ? actor.getGarage().getGarageType().name() : null)
                .build();
    }

    /** Durée de vie du jeton d'usurpation, en secondes — pour aligner le cookie sur le jeton. */
    public long getImpersonationTtlSeconds() {
        return jwtTokenProvider.getImpersonationExpirationMs() / 1000;
    }

    private UUID resolveClientId(User user) {
        if (user.getRole() == UserRole.CLIENT) {
            return clientRepository.findByUserIdOrderByCreatedAtAsc(user.getId()).stream().findFirst().map(c -> c.getId()).orElse(null);
        }
        return null;
    }

    private List<String> resolveActiveModules(User user) {
        if (user.getGarage() == null) {
            return List.of();
        }
        return garageModuleService.getEnabledModules(user.getGarage().getId()).stream()
                .map(GarageModule::name)
                .toList();
    }
}
