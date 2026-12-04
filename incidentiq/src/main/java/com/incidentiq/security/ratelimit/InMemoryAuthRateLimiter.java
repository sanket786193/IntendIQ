package com.incidentiq.security.ratelimit;

import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.security.config.SecurityProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Bounded, expiring in-memory authentication rate limiter for single-instance deployment.
 *
 * <p>Protects registration, login, and refresh endpoints against brute-force and credential-stuffing
 * bursts without risking permanent account lockouts or unbounded memory growth. In multi-instance
 * deployments, replace via {@code AuthRateLimiterPort} with a Redis-backed distributed limiter.
 */
@Component
public class InMemoryAuthRateLimiter {

    private final SecurityProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public InMemoryAuthRateLimiter(SecurityProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public void checkRegistration(String clientIp, String normalizedEmail) {
        if (!properties.getRateLimit().isEnabled()) {
            return;
        }
        SecurityProperties.RateLimit cfg = properties.getRateLimit();
        consume("reg:ip:" + safeKey(clientIp), cfg.getRegisterPerIpLimit(), cfg.getWindow(),
                "Too many registration attempts; please retry later");
        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            consume("reg:email:" + normalizedEmail, cfg.getRegisterPerIpLimit(), cfg.getWindow(),
                    "Too many registration attempts; please retry later");
        }
    }

    public void checkLogin(String clientIp, String normalizedEmail) {
        if (!properties.getRateLimit().isEnabled()) {
            return;
        }
        SecurityProperties.RateLimit cfg = properties.getRateLimit();
        consume("login:ip:" + safeKey(clientIp), cfg.getLoginPerIpLimit(), cfg.getWindow(),
                "Too many login attempts; please retry later");
        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            consume("login:email:" + normalizedEmail, cfg.getLoginPerEmailLimit(), cfg.getWindow(),
                    "Too many login attempts; please retry later");
            assertWithinLimit("login:fail:" + normalizedEmail, cfg.getFailedLoginLimit(), cfg.getWindow(),
                    "Too many failed login attempts; please retry later");
        }
    }

    public void recordFailedLogin(String clientIp, String normalizedEmail) {
        if (!properties.getRateLimit().isEnabled() || normalizedEmail == null || normalizedEmail.isBlank()) {
            return;
        }
        SecurityProperties.RateLimit cfg = properties.getRateLimit();
        increment("login:fail:" + normalizedEmail, cfg.getWindow());
    }

    public void resetFailedLogin(String clientIp, String normalizedEmail) {
        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            counters.remove("login:fail:" + normalizedEmail);
        }
    }

    public void checkRefresh(String clientIp) {
        if (!properties.getRateLimit().isEnabled()) {
            return;
        }
        SecurityProperties.RateLimit cfg = properties.getRateLimit();
        consume("refresh:ip:" + safeKey(clientIp), cfg.getRefreshPerIpLimit(), cfg.getWindow(),
                "Too many token refresh attempts; please retry later");
    }

    private void consume(String key, int limit, Duration window, String message) {
        Instant now = Instant.now(clock);
        evictIfNeeded(now);
        WindowCounter updated = counters.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now, window)) {
                return new WindowCounter(1, now);
            }
            return new WindowCounter(existing.count() + 1, existing.windowStart());
        });
        if (updated.count() > limit) {
            long retryAfter = Math.max(1L, window.minus(Duration.between(updated.windowStart(), now)).toSeconds());
            throw new RateLimitExceededException(message, retryAfter);
        }
    }

    private void assertWithinLimit(String key, int limit, Duration window, String message) {
        Instant now = Instant.now(clock);
        WindowCounter existing = counters.get(key);
        if (existing == null) {
            return;
        }
        if (existing.isExpired(now, window)) {
            counters.remove(key, existing);
            return;
        }
        if (existing.count() >= limit) {
            long retryAfter = Math.max(1L, window.minus(Duration.between(existing.windowStart(), now)).toSeconds());
            throw new RateLimitExceededException(message, retryAfter);
        }
    }

    private void increment(String key, Duration window) {
        Instant now = Instant.now(clock);
        evictIfNeeded(now);
        counters.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now, window)) {
                return new WindowCounter(1, now);
            }
            return new WindowCounter(existing.count() + 1, existing.windowStart());
        });
    }

    private void evictIfNeeded(Instant now) {
        int maxEntries = properties.getRateLimit().getMaxEntries();
        if (counters.size() < maxEntries) {
            return;
        }
        Duration window = properties.getRateLimit().getWindow();
        counters.entrySet().removeIf(entry -> entry.getValue().isExpired(now, window));
        if (counters.size() >= maxEntries) {
            Iterator<Map.Entry<String, WindowCounter>> it = counters.entrySet().iterator();
            int toRemove = Math.max(1, counters.size() - maxEntries + 1);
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
        boolean isExpired(Instant now, Duration window) {
            return !now.isBefore(windowStart.plus(window));
        }
    }
}
