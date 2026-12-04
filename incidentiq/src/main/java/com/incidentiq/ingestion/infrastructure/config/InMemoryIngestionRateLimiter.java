package com.incidentiq.ingestion.infrastructure.config;

import com.incidentiq.ingestion.application.port.out.IngestionRateLimiterPort;
import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import com.incidentiq.ingestion.domain.exception.IngestionRateLimitExceededException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Component;

/**
 * Bounded expiring in-memory rate limiter for ingestion endpoints.
 * Limits are charged by both HTTP request count and event count per {@code serviceId}
 * (not per credentialId) plus a non-blocking concurrency semaphore.
 */
@Component
public class InMemoryIngestionRateLimiter implements IngestionRateLimiterPort {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final IngestionProperties properties;
    private final LogIngestionMetricsPort metrics;
    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private final Semaphore concurrencySemaphore;

    public InMemoryIngestionRateLimiter(
            IngestionProperties properties,
            LogIngestionMetricsPort metrics,
            Clock clock
    ) {
        this.properties = properties;
        this.metrics = metrics;
        this.clock = clock;
        this.concurrencySemaphore = new Semaphore(properties.getRateLimit().getMaxConcurrentRequests());
    }

    @Override
    public void acquireAndCheckServiceQuota(UUID serviceId, int eventCount) {
        if (!properties.getRateLimit().isEnabled()) {
            return;
        }
        if (!concurrencySemaphore.tryAcquire()) {
            metrics.recordRateLimitRejection();
            throw new IngestionRateLimitExceededException("Ingestion concurrency capacity reached; retry shortly", 5L);
        }
        boolean releaseOnFailure = true;
        try {
            IngestionProperties.RateLimit cfg = properties.getRateLimit();
            consume("ingest:req:" + serviceId, 1, cfg.getRequestsPerMinute(),
                    "Service ingestion request rate limit exceeded");
            consume("ingest:evt:" + serviceId, Math.max(1, eventCount), cfg.getEventsPerMinute(),
                    "Service ingestion event rate limit exceeded");
            releaseOnFailure = false;
        } finally {
            if (releaseOnFailure) {
                concurrencySemaphore.release();
            }
        }
    }

    @Override
    public void releaseConcurrencySlot() {
        if (properties.getRateLimit().isEnabled()) {
            concurrencySemaphore.release();
        }
    }

    private void consume(String key, int delta, int limit, String message) {
        Instant now = Instant.now(clock);
        evictIfNeeded(now);
        WindowCounter updated = counters.compute(key, (k, existing) -> {
            if (existing == null || existing.isExpired(now)) {
                return new WindowCounter(delta, now);
            }
            return new WindowCounter(existing.count() + delta, existing.windowStart());
        });
        if (updated.count() > limit) {
            metrics.recordRateLimitRejection();
            long retryAfter = Math.max(1L, WINDOW.minus(Duration.between(updated.windowStart(), now)).toSeconds());
            throw new IngestionRateLimitExceededException(message, retryAfter);
        }
    }

    private void evictIfNeeded(Instant now) {
        int maxEntries = properties.getRateLimit().getMaxEntries();
        if (counters.size() < maxEntries) {
            return;
        }
        counters.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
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

    private record WindowCounter(int count, Instant windowStart) {
        boolean isExpired(Instant now) {
            return !now.isBefore(windowStart.plus(WINDOW));
        }
    }
}
