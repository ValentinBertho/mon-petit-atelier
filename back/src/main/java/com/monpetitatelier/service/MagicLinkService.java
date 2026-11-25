package com.monpetitatelier.service;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.MagicLink;
import com.monpetitatelier.entity.enums.MagicLinkType;
import com.monpetitatelier.repository.MagicLinkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MagicLinkService {

    private final MagicLinkRepository magicLinkRepository;
    private final AppProperties appProperties;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * Creates a magic link and returns the full URL.
     */
    @Transactional
    public String createMagicLink(MagicLinkType type, UUID targetId, Client client, Garage garage, int validityHours) {
        // Invalidate existing links for same type+target
        magicLinkRepository.findByLinkTypeAndTargetId(type, targetId)
                .forEach(existing -> existing.setUsed(true));

        String token = generateToken();
        MagicLink link = MagicLink.builder()
                .token(token)
                .linkType(type)
                .targetId(targetId)
                .client(client)
                .garage(garage)
                .expiresAt(LocalDateTime.now().plusHours(validityHours))
                .build();
        magicLinkRepository.save(link);
        return buildUrl(type, targetId, token);
    }

    /**
     * Lien d'accès au rendez-vous, mis dans les e-mails de réservation, de confirmation et de
     * rappel : ouvre l'espace client sur la fiche du RDV sans mot de passe. Valable jusqu'à deux
     * jours après le RDV (trois jours au moins, soixante au plus). Transaction à part : les
     * déclencheurs de notification tournent en lecture seule.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public String createAppointmentAccessLink(com.monpetitatelier.entity.Appointment appointment) {
        LocalDateTime until = (appointment.getEndTime() != null ? appointment.getEndTime() : appointment.getStartTime())
                .plusDays(2);
        long hours = java.time.Duration.between(LocalDateTime.now(), until).toHours();
        int validity = (int) Math.max(72, Math.min(hours, 60L * 24));
        return createMagicLink(MagicLinkType.VIEW_APPOINTMENT, appointment.getId(),
                appointment.getClient(), appointment.getGarage(), validity);
    }

    /**
     * Lien d'accès à l'espace client, demandé depuis la page « Recevoir un lien » : valable 24 h.
     * Null si un lien a déjà été envoyé à cette fiche dans les deux dernières minutes (une
     * adresse saisie en boucle ne reçoit pas un e-mail à chaque fois).
     */
    @Transactional
    public String createPortalAccessLink(Client client) {
        if (magicLinkRepository.existsByClientIdAndLinkTypeAndCreatedAtAfter(
                client.getId(), MagicLinkType.WELCOME, LocalDateTime.now().minusMinutes(2))) {
            return null;
        }
        return createMagicLink(MagicLinkType.WELCOME, client.getId(), client, null, 24);
    }

    /**
     * Validates a token and CONSUMES it (single-use): the link is marked used so it cannot be
     * replayed. Returns the link, or null if invalid/expired/already used.
     */
    @Transactional
    public MagicLink validateAndConsume(String token) {
        MagicLink link = magicLinkRepository.findByToken(token)
                .filter(MagicLink::isValid)
                .orElse(null);
        if (link == null) {
            return null;
        }
        link.setUsed(true);
        magicLinkRepository.save(link);
        return link;
    }

    /**
     * Returns the redirect path (inside the client portal) for a given link type and target.
     * Used by the magic-link auth endpoint to tell the front-end where to navigate after login.
     */
    public String buildRedirectPath(MagicLinkType type, UUID targetId) {
        return switch (type) {
            case VIEW_QUOTE, SIGN_QUOTE -> "/mon-espace/devis/" + targetId;
            case VIEW_INVOICE           -> "/mon-espace/factures/" + targetId;
            case VIEW_APPOINTMENT, CANCEL_APPOINTMENT, REBOOK_APPOINTMENT -> "/mon-espace/rendez-vous/" + targetId;
            case WELCOME                -> "/mon-espace";
        };
    }

    private String buildUrl(MagicLinkType type, UUID targetId, String token) {
        // All magic links now point to the unified handler — the redirect is resolved server-side.
        return appProperties.getUrl() + "/magic-link?token=" + token;
    }

    private String generateToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
