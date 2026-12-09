package com.incidentiq.ingestion.infrastructure.config;

import com.incidentiq.ingestion.application.port.out.IngestionRateLimiterPort;
import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import com.incidentiq.ingestion.domain.exception.IngestionRateLimitExceededException;
import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Primary distributed ingestion quota and concurrency guard backed by Redis Token Bucket
 * and admission backpressure checks when enabled.
 */
@Primary
@Component
public class DistributedIngestionRateLimiterAdapter implements IngestionRateLimiterPort {

    private final InMemoryIngestionRateLimiter localLimiter;
    private final DistributedRateLimiterPort distributedLimiter;
    private final IngestionProperties ingestionProperties;
    private final ReliabilityProperties reliabilityProperties;
    private final LogIngestionMetricsPort metrics;
    private final ObjectProvider<BackpressurePort> backpressureProvider;

    public DistributedIngestionRateLimiterAdapter(
            InMemoryIngestionRateLimiter localLimiter,
            DistributedRateLimiterPort distributedLimiter,
            IngestionProperties ingestionProperties,
            ReliabilityProperties reliabilityProperties,
            LogIngestionMetricsPort metrics,
            ObjectProvider<BackpressurePort> backpressureProvider
    ) {
        this.localLimiter = localLimiter;
        this.distributedLimiter = distributedLimiter;
        this.ingestionProperties = ingestionProperties;
        this.reliabilityProperties = reliabilityProperties;
        this.metrics = metrics;
        this.backpressureProvider = backpressureProvider;
    }

    @Override
    public void acquireAndCheckServiceQuota(UUID serviceId, int eventCount) {
        if (!ingestionProperties.getRateLimit().isEnabled()) {
            return;
        }
        BackpressurePort backpressure = backpressureProvider.getIfAvailable();
        if (backpressure != null) {
            BackpressurePort.Decision decision = backpressure.evaluateAndAdmit(BackpressurePort.WorkClass.LOG_INGESTION);
            if (!decision.admitted()) {
                metrics.recordRateLimitRejection();
                throw new IngestionRateLimitExceededException(
                        "System experiencing critical ingestion backpressure: " + decision.reason(),
                        decision.retryAfterSeconds());
            }
        }

        if (!reliabilityProperties.isRedisEnabled()) {
            localLimiter.acquireAndCheckServiceQuota(serviceId, eventCount);
            return;
        }

        IngestionProperties.RateLimit cfg = ingestionProperties.getRateLimit();
        TokenBucketPolicy reqPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.LOG_INGESTION,
                Math.max(1, cfg.getRequestsPerMinute()),
                Duration.ofMinutes(1));
        RateLimitDecision reqDecision = distributedLimiter.consume(
                RateLimitCategory.LOG_INGESTION, reqPolicy, "svc:" + serviceId, 1L);
        if (!reqDecision.allowed()) {
            metrics.recordRateLimitRejection();
            throw new IngestionRateLimitExceededException(
                    "Service ingestion request rate limit exceeded", reqDecision.retryAfterSeconds());
        }

        TokenBucketPolicy eventPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.LOG_BATCH_EVENTS,
                Math.max(1, cfg.getEventsPerMinute()),
                Duration.ofMinutes(1));
        RateLimitDecision eventDecision = distributedLimiter.consume(
                RateLimitCategory.LOG_BATCH_EVENTS, eventPolicy, "svc:" + serviceId, Math.max(1, eventCount));
        if (!eventDecision.allowed()) {
            metrics.recordRateLimitRejection();
            throw new IngestionRateLimitExceededException(
                    "Service ingestion event rate limit exceeded", eventDecision.retryAfterSeconds());
        }

        // Preserve local concurrency slot bound as well
        localLimiter.acquireAndCheckServiceQuota(serviceId, eventCount);
    }

    @Override
    public void releaseConcurrencySlot() {
        localLimiter.releaseConcurrencySlot();
    }
}
