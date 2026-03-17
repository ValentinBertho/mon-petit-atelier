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
     * Validates a token and returns the magic link (or null if invalid).
     */
    @Transactional
    public MagicLink validateAndConsume(String token) {
        return magicLinkRepository.findByToken(token)
                .filter(MagicLink::isValid)
                .orElse(null);
    }

    private String buildUrl(MagicLinkType type, UUID targetId, String token) {
        String base = appProperties.getUrl();
        return switch (type) {
            case VIEW_QUOTE    -> base + "/devis/view?token=" + token;
            case SIGN_QUOTE    -> base + "/devis/sign?token=" + token;
            case VIEW_INVOICE  -> base + "/factures/view?token=" + token;
            case VIEW_APPOINTMENT     -> base + "/rdv/view?token=" + token;
            case CANCEL_APPOINTMENT   -> base + "/rdv/cancel?token=" + token;
            case REBOOK_APPOINTMENT   -> base + "/booking?token=" + token;
        };
    }

    private String generateToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
