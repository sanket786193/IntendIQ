package com.incidentiq.ingestion.infrastructure.retention;

import com.incidentiq.ingestion.application.port.out.LogEventRepositoryPort;
import com.incidentiq.ingestion.application.port.out.LogIngestionMetricsPort;
import com.incidentiq.ingestion.infrastructure.config.IngestionProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes bounded-batch log retention cleanup based on {@code ingested_at}.
 * Uses an atomic overlap guard so single-instance scheduled runs cannot pile up.
 */
@Service
public class LogRetentionService {

    private static final Logger log = LoggerFactory.getLogger(LogRetentionService.class);
    private static final int MAX_BATCHES_PER_RUN = 100;

    private final LogEventRepositoryPort repository;
    private final LogIngestionMetricsPort metrics;
    private final IngestionProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public LogRetentionService(
            LogEventRepositoryPort repository,
            LogIngestionMetricsPort metrics,
            IngestionProperties properties,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.repository = repository;
        this.metrics = metrics;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    public RetentionRunResult purgeExpiredLogs() {
        if (!running.compareAndSet(false, true)) {
            return new RetentionRunResult(0L, Duration.ZERO, true);
        }
        long startNanos = System.nanoTime();
        long totalDeleted = 0L;
        try {
            Instant cutoff = Instant.now(clock).minus(properties.getRetention().getDuration());
            int batchSize = properties.getRetention().getDeleteBatchSize();

            for (int i = 0; i < MAX_BATCHES_PER_RUN; i++) {
                Integer deleted = transactionTemplate.execute(
                        status -> repository.deleteOlderThanBatch(cutoff, batchSize)
                );
                int count = deleted != null ? deleted : 0;
                totalDeleted += count;
                if (count < batchSize) {
                    break;
                }
            }
            metrics.recordRetentionDeleted(totalDeleted);
            Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);
            if (totalDeleted > 0) {
                log.info("Log retention cleanup deleted {} expired events in {} ms",
                        totalDeleted, elapsed.toMillis());
            }
            return new RetentionRunResult(totalDeleted, elapsed, false);
        } finally {
            running.set(false);
        }
    }

    public record RetentionRunResult(long deletedCount, Duration duration, boolean skippedOverlap) {
    }
}
