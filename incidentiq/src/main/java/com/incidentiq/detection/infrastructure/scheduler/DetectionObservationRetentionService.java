package com.incidentiq.detection.infrastructure.scheduler;

import com.incidentiq.detection.application.port.out.DetectionObservationRepositoryPort;
import com.incidentiq.detection.infrastructure.config.DetectionProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(prefix = "incidentiq.detection", name = "retention.cleanup-enabled", havingValue = "true")
public class DetectionObservationRetentionService {

    private static final Logger log = LoggerFactory.getLogger(DetectionObservationRetentionService.class);
    private static final int MAX_BATCHES_PER_RUN = 100;

    private final DetectionObservationRepositoryPort observationRepository;
    private final DetectionProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public DetectionObservationRetentionService(
            DetectionObservationRepositoryPort observationRepository,
            DetectionProperties properties,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.observationRepository = observationRepository;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${incidentiq.detection.retention.cleanup-fixed-delay:PT15M}")
    public void scheduledCleanup() {
        purgeExpiredObservations();
    }

    public long purgeExpiredObservations() {
        if (!running.compareAndSet(false, true)) {
            return 0L;
        }
        long totalDeleted = 0L;
        try {
            Instant cutoff = Instant.now(clock).minus(properties.getRetention().getObservationRetention());
            int batchSize = properties.getRetention().getCleanupBatchSize();
            for (int i = 0; i < MAX_BATCHES_PER_RUN; i++) {
                Integer deleted = transactionTemplate.execute(
                        status -> observationRepository.deleteOlderThanBatch(cutoff, batchSize)
                );
                int count = deleted != null ? deleted : 0;
                totalDeleted += count;
                if (count < batchSize) {
                    break;
                }
            }
            if (totalDeleted > 0) {
                log.info("Detection observation retention deleted {} expired rows", totalDeleted);
            }
            return totalDeleted;
        } finally {
            running.set(false);
        }
    }
}
