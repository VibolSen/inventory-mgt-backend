package com.inventory.backend.security;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class LoginRateLimiter {

    private static final int MAX_FAILURES = 10;
    private static final long WINDOW_SECONDS = 300;

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public boolean isBlocked(String key) {
        Deque<Instant> timestamps = failures.get(key);
        if (timestamps == null) return false;
        prune(timestamps);
        return timestamps.size() >= MAX_FAILURES;
    }

    public void recordFailure(String key) {
        Deque<Instant> timestamps = failures.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        prune(timestamps);
        timestamps.addLast(Instant.now());
    }

    public void clear(String key) {
        failures.remove(key);
    }

    private void prune(Deque<Instant> timestamps) {
        Instant cutoff = Instant.now().minusSeconds(WINDOW_SECONDS);
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
            timestamps.pollFirst();
        }
    }
}
