package com.inventory.backend.security;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RevokedTokenService {

    private final Map<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public void revoke(String token, long ttlMs) {
        if (token == null || token.isBlank()) return;
        cleanupExpired();
        revokedTokens.put(token, Instant.now().plusMillis(Math.max(60_000L, ttlMs)));
    }

    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) return false;
        Instant exp = revokedTokens.get(token);
        if (exp == null) return false;
        if (exp.isBefore(Instant.now())) {
            revokedTokens.remove(token);
            return false;
        }
        return true;
    }

    private void cleanupExpired() {
        Instant now = Instant.now();
        revokedTokens.entrySet().removeIf(e -> e.getValue().isBefore(now));
    }
}
