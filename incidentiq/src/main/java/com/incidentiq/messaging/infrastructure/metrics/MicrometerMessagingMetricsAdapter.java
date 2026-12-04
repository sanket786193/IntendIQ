package com.incidentiq.messaging.infrastructure.metrics;

import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort.QueueStats;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * Micrometer metrics adapter for outbox publishing, Kafka consumer processing,
 * replay audits, retention cleanup, and backlog gauges without unbounded tag cardinality.
 */
@Component
public class MicrometerMessagingMetricsAdapter implements MessagingMetricsPort {

    private final OutboxRepositoryPort outboxRepository;
    private final Clock clock;
    private final Counter outboxPublished;
    private final Counter outboxPublishFailures;
    private final Counter outboxRetries;
    private final Timer outboxPublishDuration;
    private final Counter consumerProcessed;
    private final Counter consumerDuplicates;
    private final Counter consumerFailures;
    private final Counter consumerRetries;
    private final Counter consumerDeadLetter;
    private final Timer consumerProcessingDuration;
    private final Counter replayRequests;
    private final Counter replaySuccess;
    private final Counter replayFailures;
    private final Counter outboxRetentionDeleted;
    private final Counter receiptRetentionDeleted;

    private final AtomicLong cachedPending = new AtomicLong(0);
    private final AtomicLong cachedProcessing = new AtomicLong(0);
    private final AtomicLong cachedFailed = new AtomicLong(0);
    private final AtomicLong cachedOldestAgeSeconds = new AtomicLong(0);
    private volatile long lastStatsRefreshMillis = 0L;

    public MicrometerMessagingMetricsAdapter(
            MeterRegistry meterRegistry,
            OutboxRepositoryPort outboxRepository,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.clock = clock;

        Gauge.builder("incidentiq.outbox.pending", this, m -> {
                    m.refreshStatsIfStale();
                    return m.cachedPending.get();
                })
                .description("Current count of pending outbox events")
                .register(meterRegistry);
        Gauge.builder("incidentiq.outbox.processing", this, m -> {
                    m.refreshStatsIfStale();
                    return m.cachedProcessing.get();
                })
                .description("Current count of in-flight claimed outbox events")
                .register(meterRegistry);
        Gauge.builder("incidentiq.outbox.failed", this, m -> {
                    m.refreshStatsIfStale();
                    return m.cachedFailed.get();
                })
                .description("Current count of permanently failed outbox events")
                .register(meterRegistry);
        Gauge.builder("incidentiq.outbox.oldest.pending.age", this, m -> {
                    m.refreshStatsIfStale();
                    return m.cachedOldestAgeSeconds.get();
                })
                .description("Age in seconds of the oldest pending outbox event")
                .register(meterRegistry);

        this.outboxPublished = Counter.builder("incidentiq.outbox.published").register(meterRegistry);
        this.outboxPublishFailures = Counter.builder("incidentiq.outbox.publish.failures").register(meterRegistry);
        this.outboxRetries = Counter.builder("incidentiq.outbox.retries").register(meterRegistry);
        this.outboxPublishDuration = Timer.builder("incidentiq.outbox.publish.duration").register(meterRegistry);

        this.consumerProcessed = Counter.builder("incidentiq.kafka.consumer.processed").register(meterRegistry);
        this.consumerDuplicates = Counter.builder("incidentiq.kafka.consumer.duplicates").register(meterRegistry);
        this.consumerFailures = Counter.builder("incidentiq.kafka.consumer.failures").register(meterRegistry);
        this.consumerRetries = Counter.builder("incidentiq.kafka.consumer.retries").register(meterRegistry);
        this.consumerDeadLetter = Counter.builder("incidentiq.kafka.consumer.deadletter").register(meterRegistry);
        this.consumerProcessingDuration = Timer.builder("incidentiq.kafka.consumer.processing.duration").register(meterRegistry);

        this.replayRequests = Counter.builder("incidentiq.kafka.replay.requests").register(meterRegistry);
        this.replaySuccess = Counter.builder("incidentiq.kafka.replay.success").register(meterRegistry);
        this.replayFailures = Counter.builder("incidentiq.kafka.replay.failures").register(meterRegistry);

        this.outboxRetentionDeleted = Counter.builder("incidentiq.outbox.retention.deleted").register(meterRegistry);
        this.receiptRetentionDeleted = Counter.builder("incidentiq.kafka.consumer.receipt.retention.deleted").register(meterRegistry);
    }

    private void refreshStatsIfStale() {
        long nowMs = clock.millis();
        if (nowMs - lastStatsRefreshMillis < 2_000L) {
            return;
        }
        try {
            QueueStats stats = outboxRepository.loadQueueStats();
            cachedPending.set(stats.pendingCount());
            cachedProcessing.set(stats.processingCount());
            cachedFailed.set(stats.failedCount());
            if (stats.oldestPendingCreatedAt() != null) {
                long age = Math.max(0L, Duration.between(stats.oldestPendingCreatedAt(), Instant.now(clock)).getSeconds());
                cachedOldestAgeSeconds.set(age);
            } else {
                cachedOldestAgeSeconds.set(0L);
            }
            lastStatsRefreshMillis = nowMs;
        } catch (RuntimeException ignored) {
            // Do not crash metric scrapes if datasource is unavailable
        }
    }

    @Override public void recordOutboxPublished() { outboxPublished.increment(); }
    @Override public void recordOutboxPublishFailure() { outboxPublishFailures.increment(); }
    @Override public void recordOutboxRetry() { outboxRetries.increment(); }
    @Override public void recordOutboxPublishDuration(Duration duration) { outboxPublishDuration.record(duration); }
    @Override public void recordConsumerProcessed() { consumerProcessed.increment(); }
    @Override public void recordConsumerDuplicate() { consumerDuplicates.increment(); }
    @Override public void recordConsumerFailure() { consumerFailures.increment(); }
    @Override public void recordConsumerRetry() { consumerRetries.increment(); }
    @Override public void recordConsumerDeadLetter() { consumerDeadLetter.increment(); }
    @Override public void recordConsumerProcessingDuration(Duration duration) { consumerProcessingDuration.record(duration); }
    @Override public void recordReplayRequest() { replayRequests.increment(); }
    @Override public void recordReplaySuccess() { replaySuccess.increment(); }
    @Override public void recordReplayFailure() { replayFailures.increment(); }
    @Override public void recordOutboxRetentionDeleted(long count) { if (count > 0) outboxRetentionDeleted.increment(count); }
    @Override public void recordReceiptRetentionDeleted(long count) { if (count > 0) receiptRetentionDeleted.increment(count); }
}
