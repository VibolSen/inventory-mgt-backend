package com.inventory.backend;

import com.inventory.backend.security.LoginRateLimiter;
import com.inventory.backend.security.RevokedTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class Phase4SecurityHardeningTest {

    @Autowired
    private RevokedTokenService revokedTokenService;

    @Autowired
    private LoginRateLimiter loginRateLimiter;

    @Test
    void tokenRevocationAndLoginRateLimiterWork() {
        String fakeJwt = "test-jwt-" + System.currentTimeMillis();
        assertFalse(revokedTokenService.isRevoked(fakeJwt));
        revokedTokenService.revoke(fakeJwt, 60_000L);
        assertTrue(revokedTokenService.isRevoked(fakeJwt));

        String key = "brute-user|127.0.0.1";
        loginRateLimiter.clear(key);
        for (int i = 0; i < 10; i++) {
            assertFalse(loginRateLimiter.isBlocked(key));
            loginRateLimiter.recordFailure(key);
        }
        assertTrue(loginRateLimiter.isBlocked(key));
        loginRateLimiter.clear(key);
        assertFalse(loginRateLimiter.isBlocked(key));
    }
}
