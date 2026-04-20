package com.monpetitatelier.service;

import com.monpetitatelier.entity.TokenBlacklist;
import com.monpetitatelier.repository.TokenBlacklistRepository;
import com.monpetitatelier.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenBlacklistService {

    private final TokenBlacklistRepository tokenBlacklistRepository;
    private final JwtTokenProvider jwtTokenProvider;

    public boolean isBlacklisted(String token) {
        String jti = jwtTokenProvider.extractJtiFromToken(token);
        if (jti == null) return false;
        return tokenBlacklistRepository.existsById(jti);
    }

    @Transactional
    public void blacklistToken(String token) {
        String jti = jwtTokenProvider.extractJtiFromToken(token);
        if (jti == null) return;

        LocalDateTime expiresAt = jwtTokenProvider.extractExpirationFromToken(token);
        UUID userId = jwtTokenProvider.extractUserIdFromToken(token);

        TokenBlacklist entry = TokenBlacklist.builder()
                .jti(jti)
                .userId(userId)
                .revokedAt(LocalDateTime.now())
                .expiresAt(expiresAt != null ? expiresAt : LocalDateTime.now().plusDays(30))
                .build();

        tokenBlacklistRepository.save(entry);
        log.info("[AUTH] Token blacklisted: jti={} userId={}", jti, userId);
    }

    @Scheduled(fixedRate = 3_600_000)
    @Transactional
    public void cleanupExpiredTokens() {
        tokenBlacklistRepository.deleteExpiredTokens(LocalDateTime.now());
        log.debug("[AUTH] Expired blacklisted tokens cleaned up");
    }
}
