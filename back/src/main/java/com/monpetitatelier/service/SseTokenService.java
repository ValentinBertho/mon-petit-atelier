package com.monpetitatelier.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SseTokenService {

    private record TokenEntry(String email, Instant expiresAt) {}

    private final Map<String, TokenEntry> store = new ConcurrentHashMap<>();

    public String createToken(String email) {
        String token = UUID.randomUUID().toString();
        store.put(token, new TokenEntry(email, Instant.now().plusSeconds(30)));
        return token;
    }

    public String consumeToken(String token) {
        TokenEntry entry = store.remove(token);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) return null;
        return entry.email();
    }

    @Scheduled(fixedRate = 60_000)
    public void cleanup() {
        Instant now = Instant.now();
        store.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
    }
}
