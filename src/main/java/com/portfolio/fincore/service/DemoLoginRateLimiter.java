package com.portfolio.fincore.service;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DemoLoginRateLimiter {
    private static final int MAX_ATTEMPTS = 20;
    private static final int MAX_ADDRESSES = 10_000;
    private static final long WINDOW_MILLIS = 60_000;

    private final Clock clock;
    private final Map<String, Window> windows = new HashMap<>();
    private long nextPruneAt = Long.MIN_VALUE;

    public DemoLoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public synchronized long retryAfterSeconds(String address) {
        long now = clock.millis();
        Window current = windows.get(address);
        if (current != null && now < current.resetAt()) {
            if (current.attempts() >= MAX_ATTEMPTS) {
                return (current.resetAt() - now + 999) / 1_000;
            }
            windows.put(address, new Window(current.resetAt(), current.attempts() + 1));
            return 0;
        }

        if (current == null && windows.size() >= MAX_ADDRESSES) {
            if (now >= nextPruneAt) {
                windows.values().removeIf(window -> now >= window.resetAt());
                nextPruneAt = now + 1_000;
            }
            if (windows.size() >= MAX_ADDRESSES) return WINDOW_MILLIS / 1_000;
        }

        windows.put(address, new Window(now + WINDOW_MILLIS, 1));
        return 0;
    }

    private record Window(long resetAt, int attempts) {}
}
