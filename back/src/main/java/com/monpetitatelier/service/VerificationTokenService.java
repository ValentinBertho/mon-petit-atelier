package com.monpetitatelier.service;

import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.TokenType;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.VerificationTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class VerificationTokenService {

    private final VerificationTokenRepository tokenRepository;
    private static final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public VerificationToken createToken(User user, TokenType type, int expiryHours) {
        // Delete any existing tokens for this user and type
        tokenRepository.deleteByUserIdAndType(user.getId(), type);

        // Generate a secure random token
        byte[] randomBytes = new byte[48];
        secureRandom.nextBytes(randomBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        // Create and save the token
        VerificationToken verificationToken = VerificationToken.builder()
                .token(token)
                .user(user)
                .type(type)
                .expiryDate(LocalDateTime.now().plusHours(expiryHours))
                .used(false)
                .build();

        return tokenRepository.save(verificationToken);
    }

    public VerificationToken validateToken(String token) {
        String normalizedToken = token == null ? null : token.trim();

        if (!StringUtils.hasText(normalizedToken)) {
            throw new IllegalArgumentException("Token manquant");
        }

        VerificationToken verificationToken = tokenRepository.findByTokenWithUser(normalizedToken)
                .orElseThrow(() -> new ResourceNotFoundException("Token", "token", normalizedToken));

        if (verificationToken.isUsed()) {
            throw new IllegalStateException("Token has already been used");
        }

        if (verificationToken.isExpired()) {
            throw new IllegalStateException("Token has expired");
        }

        return verificationToken;
    }

    @Transactional
    public void markTokenAsUsed(VerificationToken token) {
        token.setUsed(true);
        tokenRepository.save(token);
    }

    @Transactional
    public void deleteExpiredTokens() {
        tokenRepository.deleteExpiredTokens(LocalDateTime.now());
    }
}
