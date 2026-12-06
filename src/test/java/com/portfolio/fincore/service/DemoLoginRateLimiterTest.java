package com.portfolio.fincore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class DemoLoginRateLimiterTest {
    @Test
    void boundsAddressStorageAndPrunesExpiredWindowsWithoutReplacingActiveBudgets() {
        Clock clock = mock(Clock.class);
        DemoLoginRateLimiter limiter = new DemoLoginRateLimiter(clock);
        for (int address = 0; address < 10_000; address++) {
            assertEquals(0, limiter.retryAfterSeconds("test-peer-" + address));
        }
        assertEquals(60, limiter.retryAfterSeconds("new-peer"));
        assertEquals(60, limiter.retryAfterSeconds("other-peer"));
        for (int attempt = 1; attempt < 20; attempt++) {
            assertEquals(0, limiter.retryAfterSeconds("test-peer-0"));
        }
        assertEquals(60, limiter.retryAfterSeconds("test-peer-0"));
        when(clock.millis()).thenReturn(60_000L);
        assertEquals(0, limiter.retryAfterSeconds("new-peer"));
    }

    @Test
    void simultaneousRequestsShareOneAddressBudget() throws Exception {
        var pool = Executors.newFixedThreadPool(4);
        var start = new CountDownLatch(1);
        var limiter = new DemoLoginRateLimiter(Clock.fixed(java.time.Instant.EPOCH, java.time.ZoneOffset.UTC));
        try {
            var results = java.util.stream.IntStream.range(0, 24).mapToObj(i -> pool.submit(() -> {
                start.await();
                return limiter.retryAfterSeconds("same-peer");
            })).toList();
            start.countDown();
            int admitted = 0;
            for (var result : results) {
                if (result.get(5, TimeUnit.SECONDS) == 0) admitted++;
            }
            assertEquals(20, admitted);
        } finally {
            pool.shutdownNow();
        }
    }
}
