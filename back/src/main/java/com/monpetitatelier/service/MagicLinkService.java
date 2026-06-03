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
