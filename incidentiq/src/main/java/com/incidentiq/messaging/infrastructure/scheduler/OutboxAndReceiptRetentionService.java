package com.incidentiq.messaging.infrastructure.scheduler;

import com.incidentiq.messaging.application.port.out.ConsumerReceiptRepositoryPort;
import com.incidentiq.messaging.application.port.out.MessagingMetricsPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Bounded-batch retention cleanup for eligible {@code PUBLISHED} outbox events and
 * expired {@code consumer_receipts}. Never deletes {@code PENDING} or {@code FAILED} outbox records.
 */
@Service
public class OutboxAndReceiptRetentionService {

    private static final Logger log = LoggerFactory.getLogger(OutboxAndReceiptRetentionService.class);
    private static final int MAX_BATCHES_PER_RUN = 100;

    private final OutboxRepositoryPort outboxRepository;
    private final ConsumerReceiptRepositoryPort receiptRepository;
    private final MessagingMetricsPort metrics;
    private final MessagingProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    private final AtomicBoolean outboxCleanupRunning = new AtomicBoolean(false);
    private final AtomicBoolean receiptCleanupRunning = new AtomicBoolean(false);

    public OutboxAndReceiptRetentionService(
            OutboxRepositoryPort outboxRepository,
            ConsumerReceiptRepositoryPort receiptRepository,
            MessagingMetricsPort metrics,
            MessagingProperties properties,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.receiptRepository = receiptRepository;
        this.metrics = metrics;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${incidentiq.messaging.outbox.cleanup-fixed-delay:PT1H}")
    public void scheduledOutboxCleanup() {
        purgePublishedOutbox();
    }

    @Scheduled(fixedDelayString = "${incidentiq.messaging.consumer.receipt-cleanup-fixed-delay:PT6H}")
    public void scheduledReceiptCleanup() {
        purgeExpiredReceipts();
    }

    public long purgePublishedOutbox() {
        if (!outboxCleanupRunning.compareAndSet(false, true)) {
            return 0L;
        }
        long totalDeleted = 0L;
        try {
            Instant cutoff = Instant.now(clock).minus(properties.getOutbox().getPublishedRetention());
            int batchSize = properties.getOutbox().getCleanupBatchSize();
            for (int i = 0; i < MAX_BATCHES_PER_RUN; i++) {
                Integer deleted = transactionTemplate.execute(
                        status -> outboxRepository.deletePublishedOlderThanBatch(cutoff, batchSize)
                );
                int count = deleted != null ? deleted : 0;
                totalDeleted += count;
                if (count < batchSize) {
                    break;
                }
            }
            if (totalDeleted > 0) {
                metrics.recordOutboxRetentionDeleted(totalDeleted);
                log.info("Outbox retention cleanup deleted {} PUBLISHED events", totalDeleted);
            }
            return totalDeleted;
        } finally {
            outboxCleanupRunning.set(false);
        }
    }

    public long purgeExpiredReceipts() {
        if (!receiptCleanupRunning.compareAndSet(false, true)) {
            return 0L;
        }
        long totalDeleted = 0L;
        try {
            Instant cutoff = Instant.now(clock).minus(properties.getConsumer().getReceiptRetention());
            int batchSize = properties.getConsumer().getReceiptCleanupBatchSize();
            for (int i = 0; i < MAX_BATCHES_PER_RUN; i++) {
                Integer deleted = transactionTemplate.execute(
                        status -> receiptRepository.deleteOlderThanBatch(cutoff, batchSize)
                );
                int count = deleted != null ? deleted : 0;
                totalDeleted += count;
                if (count < batchSize) {
                    break;
                }
            }
            if (totalDeleted > 0) {
                metrics.recordReceiptRetentionDeleted(totalDeleted);
                log.info("Consumer receipt retention cleanup deleted {} expired receipts", totalDeleted);
            }
            return totalDeleted;
        } finally {
            receiptCleanupRunning.set(false);
        }
    }
}
