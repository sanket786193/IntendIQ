package com.incidentiq.analysis.infrastructure.metrics;

import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class MicrometerAnalysisMetricsAdapter implements AnalysisMetricsPort {

    private final MeterRegistry registry;
    private final InvestigationRepositoryPort repository;
    private final Clock clock;

    private final Counter jobsCancelled;
    private final Counter contextTruncated;
    private final Counter responseInvalid;
    private final Timer contextDuration;
    private final Timer responseValidationDuration;
    private final Counter invalidEvidenceRefs;

    private final AtomicLong cachedPendingOrRunning = new AtomicLong(0);
    private volatile long lastRefreshMs = 0L;

    public MicrometerAnalysisMetricsAdapter(
            MeterRegistry registry,
            InvestigationRepositoryPort repository,
            Clock clock
    ) {
        this.registry = registry;
        this.repository = repository;
        this.clock = clock;

        this.jobsCancelled = Counter.builder("incidentiq.ai.jobs.cancelled").register(registry);
        this.contextTruncated = Counter.builder("incidentiq.ai.context.truncated").register(registry);
        this.responseInvalid = Counter.builder("incidentiq.ai.response.invalid").register(registry);
        this.contextDuration = Timer.builder("incidentiq.ai.context.duration").register(registry);
        this.responseValidationDuration = Timer.builder("incidentiq.ai.response.validation.duration").register(registry);
        this.invalidEvidenceRefs = Counter.builder("incidentiq.ai.evidence.invalid.references").register(registry);

        Gauge.builder("incidentiq.ai.jobs.queued", this, adapter -> {
            adapter.refreshGaugeIfStale();
            return adapter.cachedPendingOrRunning.get();
        }).register(registry);
    }

    private void refreshGaugeIfStale() {
        long nowMs = clock.millis();
        if (nowMs - lastRefreshMs < 3_000L) {
            return;
        }
        try {
            cachedPendingOrRunning.set(repository.countQueuedOrRunningJobs());
            lastRefreshMs = nowMs;
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void recordJobCreated(String triggerType) {
        registry.counter("incidentiq.ai.jobs.created", "trigger", safeTag(triggerType)).increment();
    }

    @Override
    public void recordJobCompleted(String provider, Duration queueDelay, Duration totalDuration) {
        String p = safeTag(provider);
        registry.counter("incidentiq.ai.jobs.completed", "provider", p).increment();
        if (queueDelay != null && !queueDelay.isNegative()) {
            registry.timer("incidentiq.ai.jobs.queue.delay", "provider", p).record(queueDelay);
        }
        if (totalDuration != null && !totalDuration.isNegative()) {
            registry.timer("incidentiq.ai.jobs.total.duration", "provider", p).record(totalDuration);
        }
    }

    @Override
    public void recordJobFailed(String provider, String failureCode) {
        registry.counter("incidentiq.ai.jobs.failed", "provider", safeTag(provider), "code", safeTag(failureCode))
                .increment();
    }

    @Override
    public void recordJobCancelled() {
        jobsCancelled.increment();
    }

    @Override
    public void recordJobRetried(String provider) {
        registry.counter("incidentiq.ai.jobs.retried", "provider", safeTag(provider)).increment();
    }

    @Override
    public void recordProviderRequest(String provider) {
        registry.counter("incidentiq.ai.provider.requests", "provider", safeTag(provider)).increment();
    }

    @Override
    public void recordProviderFailure(String provider, String failureCode) {
        registry.counter("incidentiq.ai.provider.failures", "provider", safeTag(provider), "code", safeTag(failureCode))
                .increment();
    }

    @Override
    public void recordProviderTimeout(String provider) {
        registry.counter("incidentiq.ai.provider.timeouts", "provider", safeTag(provider)).increment();
    }

    @Override
    public void recordProviderDuration(String provider, Duration duration) {
        if (duration != null && !duration.isNegative()) {
            registry.timer("incidentiq.ai.provider.duration", "provider", safeTag(provider)).record(duration);
        }
    }

    @Override
    public void recordContextBuilt(Duration duration, boolean truncated, int evidenceCount) {
        if (duration != null && !duration.isNegative()) {
            contextDuration.record(duration);
        }
        if (truncated) {
            contextTruncated.increment();
        }
        registry.summary("incidentiq.ai.context.evidence.count").record(evidenceCount);
    }

    @Override
    public void recordResponseInvalid() {
        responseInvalid.increment();
    }

    @Override
    public void recordResponseValidationDuration(Duration duration) {
        if (duration != null && !duration.isNegative()) {
            responseValidationDuration.record(duration);
        }
    }

    @Override
    public void recordInvalidEvidenceReferences(int count) {
        if (count > 0) {
            invalidEvidenceRefs.increment(count);
        }
    }

    @Override
    public void recordTokens(String provider, long inputTokens, long outputTokens) {
        String p = safeTag(provider);
        if (inputTokens > 0) {
            registry.counter("incidentiq.ai.tokens.input", "provider", p).increment(inputTokens);
        }
        if (outputTokens > 0) {
            registry.counter("incidentiq.ai.tokens.output", "provider", p).increment(outputTokens);
        }
    }

    @Override
    public void recordToolCalls(String provider, int count) {
        if (count > 0) {
            registry.counter("incidentiq.ai.tool.calls", "provider", safeTag(provider)).increment(count);
        }
    }

    @Override
    public void recordFeedbackSubmitted(String feedbackType) {
        registry.counter("incidentiq.ai.feedback.submitted", "type", safeTag(feedbackType)).increment();
    }

    private String safeTag(String raw) {
        return (raw == null || raw.isBlank()) ? "UNKNOWN" : raw.trim().toUpperCase();
    }
}
