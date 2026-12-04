package com.incidentiq.security.ratelimit;

import com.incidentiq.common.exception.RateLimitExceededException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Bounded expiring limiter for invalid service API key attempts per client IP.
 */
@Component
public class ServiceCredentialAttemptLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_ENTRIES = 10_000;
    private static final int INVALID_ATTEMPTS_PER_MINUTE = 30;

    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public ServiceCredentialAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public void checkAllowed(String clientIp) {
        String key = "svcauth:ip:" + safeKey(clientIp);
        Instant now = Instant.now(clock);
        WindowCounter existing = counters.get(key);
        if (existing == null) {
            return;
        }
        if (existing.isExpired(now)) {
            counters.remove(key, existing);
            return;
        }
        if (existing.count() >= INVALID_ATTEMPTS_PER_MINUTE) {
            long retryAfter = Math.max(1L, WINDOW.minus(Duration.between(existing.windowStart(), now)).toSeconds());
            throw new RateLimitExceededException("Too many invalid API key attempts; retry later", retryAfter);
        }
    }

    public void recordFailure(String clientIp) {
        String key = "svcauth:ip:" + safeKey(clientIp);
        Instant now = Instant.now(clock);
        evictIfNeeded(now);
        counters.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now)) {
                return new WindowCounter(1, now);
            }
            return new WindowCounter(existing.count() + 1, existing.windowStart());
        });
    }

    public void reset(String clientIp) {
        counters.remove("svcauth:ip:" + safeKey(clientIp));
    }

    private void evictIfNeeded(Instant now) {
        if (counters.size() < MAX_ENTRIES) {
            return;
        }
        counters.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        if (counters.size() >= MAX_ENTRIES) {
            Iterator<Map.Entry<String, WindowCounter>> it = counters.entrySet().iterator();
            int toRemove = Math.max(1, counters.size() - MAX_ENTRIES + 1);
            while (it.hasNext() && toRemove > 0) {
                it.next();
                it.remove();
                toRemove--;
            }
        }
    }

    private String safeKey(String clientIp) {
        return (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
    }

    private record WindowCounter(int count, Instant windowStart) {
        boolean isExpired(Instant now) {
            return !now.isBefore(windowStart.plus(WINDOW));
        }
    }
}
