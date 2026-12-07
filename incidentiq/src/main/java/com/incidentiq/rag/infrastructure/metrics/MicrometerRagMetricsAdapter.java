package com.incidentiq.rag.infrastructure.metrics;

import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort;
import com.incidentiq.rag.application.port.out.RagMetricsPort;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

@Component
public class MicrometerRagMetricsAdapter implements RagMetricsPort {

    private final MeterRegistry registry;
    private final KnowledgeRepositoryPort repository;
    private final Clock clock;

    private final Counter docsDeleted;
    private final Counter embCacheHits;
    private final Counter invalidCitations;
    private final Timer indexingDuration;
    private final Timer semanticDuration;
    private final Timer keywordDuration;
    private final Timer fusionDuration;
    private final DistributionSummary contextTokens;
    private final Counter contextTruncated;
    private final Counter jobsCompleted;
    private final AtomicLong cachedQueued = new AtomicLong(0);
    private volatile long lastRefreshMs = 0L;

    public MicrometerRagMetricsAdapter(
            MeterRegistry registry,
            KnowledgeRepositoryPort repository,
            Clock clock
    ) {
        this.registry = registry;
        this.repository = repository;
        this.clock = clock;

        this.docsDeleted = Counter.builder("incidentiq.rag.documents.deleted").register(registry);
        this.embCacheHits = Counter.builder("incidentiq.rag.embedding.cache.hits").register(registry);
        this.invalidCitations = Counter.builder("incidentiq.rag.citations.invalid").register(registry);
        this.indexingDuration = Timer.builder("incidentiq.rag.indexing.duration").register(registry);
        this.semanticDuration = Timer.builder("incidentiq.rag.retrieval.semantic.duration").register(registry);
        this.keywordDuration = Timer.builder("incidentiq.rag.retrieval.keyword.duration").register(registry);
        this.fusionDuration = Timer.builder("incidentiq.rag.retrieval.fusion.duration").register(registry);
        this.contextTokens = DistributionSummary.builder("incidentiq.rag.context.tokens").register(registry);
        this.contextTruncated = Counter.builder("incidentiq.rag.context.truncated").register(registry);
        this.jobsCompleted = Counter.builder("incidentiq.rag.indexing.jobs.completed").register(registry);

        Gauge.builder("incidentiq.rag.indexing.jobs.queued", this, a -> {
            a.refreshQueued();
            return a.cachedQueued.get();
        }).register(registry);
    }

    private void refreshQueued() {
        long now = clock.millis();
        if (now - lastRefreshMs < 3_000L) {
            return;
        }
        try {
            cachedQueued.set(repository.countQueuedOrRunningJobs());
            lastRefreshMs = now;
        } catch (RuntimeException ignored) {
        }
    }

    @Override public void recordDocumentCreated(String documentType) {
        registry.counter("incidentiq.rag.documents.created", "type", safe(documentType)).increment();
    }

    @Override public void recordDocumentIndexed(String documentType) {
        registry.counter("incidentiq.rag.documents.indexed", "type", safe(documentType)).increment();
        jobsCompleted.increment();
    }

    @Override public void recordDocumentFailed(String documentType, String failureCode) {
        registry.counter("incidentiq.rag.documents.failed", "type", safe(documentType), "code", safe(failureCode)).increment();
    }

    @Override public void recordDocumentDeleted() { docsDeleted.increment(); }
    @Override public void recordIndexingDuration(Duration d) { indexingDuration.record(d); }

    @Override public void recordEmbeddingRequest(String provider) {
        registry.counter("incidentiq.rag.embedding.requests", "provider", safe(provider)).increment();
    }

    @Override public void recordEmbeddingFailure(String provider, String failureCode) {
        registry.counter("incidentiq.rag.embedding.failures", "provider", safe(provider), "code", safe(failureCode)).increment();
    }

    @Override public void recordEmbeddingDuration(String provider, Duration d) {
        registry.timer("incidentiq.rag.embedding.duration", "provider", safe(provider)).record(d);
    }

    @Override public void recordEmbeddingCacheHit() { embCacheHits.increment(); }

    @Override public void recordEmbeddingTokens(String provider, long inputTokens) {
        if (inputTokens > 0) {
            registry.counter("incidentiq.rag.embedding.tokens", "provider", safe(provider)).increment(inputTokens);
        }
    }

    @Override public void recordSearchRequest(String strategy) {
        registry.counter("incidentiq.rag.search.requests", "strategy", safe(strategy)).increment();
    }

    @Override public void recordSearchDuration(String strategy, Duration d) {
        registry.timer("incidentiq.rag.search.duration", "strategy", safe(strategy)).record(d);
    }

    @Override public void recordSearchResults(String strategy, int count) {
        registry.summary("incidentiq.rag.search.results", "strategy", safe(strategy)).record(count);
        if (count == 0) {
            registry.counter("incidentiq.rag.search.empty", "strategy", safe(strategy)).increment();
        }
    }

    @Override public void recordSearchFailure(String strategy) {
        registry.counter("incidentiq.rag.search.failures", "strategy", safe(strategy)).increment();
    }

    @Override public void recordSemanticDuration(Duration d) { semanticDuration.record(d); }
    @Override public void recordKeywordDuration(Duration d) { keywordDuration.record(d); }
    @Override public void recordFusionDuration(Duration d) { fusionDuration.record(d); }

    @Override public void recordContextTokens(int tokens, boolean truncated) {
        contextTokens.record(tokens);
        if (truncated) contextTruncated.increment();
    }

    @Override public void recordInvalidCitation() { invalidCitations.increment(); }

    private static String safe(String v) {
        return (v == null || v.isBlank()) ? "UNKNOWN" : v;
    }
}
