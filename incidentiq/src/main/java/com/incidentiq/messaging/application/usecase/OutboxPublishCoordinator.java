package com.incidentiq.messaging.application.usecase;

import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.application.port.out.EventPublisherPort;
import com.incidentiq.messaging.application.port.out.MessagingConfigPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.domain.exception.NonRetryableEventException;
import com.incidentiq.messaging.domain.model.OutboxEvent;
import com.incidentiq.messaging.domain.service.BackoffCalculator;
import com.incidentiq.messaging.domain.service.ErrorMessageSanitizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.DoubleSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Coordinates claiming pending outbox records in short lock-free-to-Kafka transactions,
 * publishing asynchronously with bounded concurrency and awaiting broker acks, and fencing
 * status transitions using per-batch {@code claimToken}.
 */
@Service
public class OutboxPublishCoordinator {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublishCoordinator.class);

    private final OutboxRepositoryPort outboxRepository;
    private final EventPublisherPort eventPublisher;
    private final EventEnvelopeCodecPort codec;
    private final MessagingConfigPort config;
    private final MessagingMetricsPort metrics;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final String workerId;
    private final DoubleSupplier jitterSource;

    @org.springframework.beans.factory.annotation.Autowired
    public OutboxPublishCoordinator(
            OutboxRepositoryPort outboxRepository,
            EventPublisherPort eventPublisher,
            EventEnvelopeCodecPort codec,
            MessagingConfigPort config,
            MessagingMetricsPort metrics,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this(
                outboxRepository,
                eventPublisher,
                codec,
                config,
                metrics,
                transactionTemplate,
                clock,
                "outbox-worker-" + UUID.randomUUID().toString().substring(0, 8),
                Math::random
        );
    }

    public OutboxPublishCoordinator(
            OutboxRepositoryPort outboxRepository,
            EventPublisherPort eventPublisher,
            EventEnvelopeCodecPort codec,
            MessagingConfigPort config,
            MessagingMetricsPort metrics,
            TransactionTemplate transactionTemplate,
            Clock clock,
            String workerId,
            DoubleSupplier jitterSource
    ) {
        this.outboxRepository = outboxRepository;
        this.eventPublisher = eventPublisher;
        this.codec = codec;
        this.config = config;
        this.metrics = metrics;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
        this.workerId = workerId;
        this.jitterSource = jitterSource;
    }

    public int recoverExpiredClaims() {
        Integer recovered = transactionTemplate.execute(status ->
                outboxRepository.recoverExpiredClaims(
                        Instant.now(clock),
                        config.outboxMaxAttempts(),
                        config.outboxBatchSize()
                )
        );
        return recovered != null ? recovered : 0;
    }

    public int publishNextBatch(Executor executor) {
        UUID claimToken = UUID.randomUUID();
        Instant claimNow = Instant.now(clock);
        Instant leaseUntil = claimNow.plus(config.outboxClaimDuration());

        // Short transaction: claim batch & commit before any Kafka network I/O
        List<OutboxEvent> claimed = transactionTemplate.execute(status ->
                outboxRepository.claimPendingBatch(
                        workerId,
                        claimToken,
                        claimNow,
                        leaseUntil,
                        config.outboxBatchSize()
                )
        );
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }

        List<CompletableFuture<Void>> futures = new ArrayList<>(claimed.size());
        for (OutboxEvent event : claimed) {
            futures.add(CompletableFuture.runAsync(() -> publishSingleEvent(event, claimToken), executor));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        return claimed.size();
    }

    void publishSingleEvent(OutboxEvent event, UUID claimToken) {
        long startNanos = System.nanoTime();
        try {
            if (!config.allowedTopics().contains(event.topic())) {
                transactionTemplate.executeWithoutResult(status ->
                        outboxRepository.markFailed(
                                event.id(),
                                claimToken,
                                event.attemptCount() + 1,
                                "Disallowed outbox target topic: " + event.topic()
                        )
                );
                metrics.recordOutboxPublishFailure();
                return;
            }

            Instant publishStamp = Instant.now(clock);
            String wirePayload = codec.serializeWithPublishedAt(event.payloadJson(), publishStamp);

            EventEnvelopeCodecPort.ParsedEnvelopeHeader header = codec.peekHeader(event.payloadJson());
            eventPublisher.publish(
                    event.topic(),
                    event.partitionKey(),
                    event.id(),
                    event.eventType(),
                    event.schemaVersion(),
                    header.correlationId(),
                    header.traceId(),
                    event.replayCount(),
                    wirePayload
            );

            Boolean updated = transactionTemplate.execute(status ->
                    outboxRepository.markPublished(event.id(), claimToken, Instant.now(clock))
            );
            if (Boolean.TRUE.equals(updated)) {
                metrics.recordOutboxPublished();
            } else {
                log.warn("Outbox event {} claimToken={} was fenced before marking PUBLISHED", event.id(), claimToken);
            }
        } catch (RuntimeException ex) {
            handlePublishFailure(event, claimToken, ex);
        } finally {
            metrics.recordOutboxPublishDuration(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    private void handlePublishFailure(OutboxEvent event, UUID claimToken, RuntimeException ex) {
        metrics.recordOutboxPublishFailure();
        int nextAttemptCount = event.attemptCount() + 1;
        String sanitizedError = ErrorMessageSanitizer.sanitize(ex);

        if (ex instanceof NonRetryableEventException || nextAttemptCount >= config.outboxMaxAttempts()) {
            Boolean updated = transactionTemplate.execute(status ->
                    outboxRepository.markFailed(event.id(), claimToken, nextAttemptCount, sanitizedError)
            );
            if (!Boolean.TRUE.equals(updated)) {
                log.warn("Stale claim {} could not mark event {} FAILED", claimToken, event.id());
            }
            return;
        }

        Duration backoff = BackoffCalculator.exponentialWithJitter(
                nextAttemptCount,
                config.outboxInitialBackoff(),
                config.outboxMaxBackoff(),
                jitterSource.getAsDouble()
        );
        Instant nextAttemptAt = Instant.now(clock).plus(backoff);
        Boolean rescheduled = transactionTemplate.execute(status ->
                outboxRepository.scheduleRetry(event.id(), claimToken, nextAttemptCount, nextAttemptAt, sanitizedError)
        );
        if (Boolean.TRUE.equals(rescheduled)) {
            metrics.recordOutboxRetry();
        } else {
            log.warn("Stale claim {} could not reschedule retry for event {}", claimToken, event.id());
        }
    }
}
