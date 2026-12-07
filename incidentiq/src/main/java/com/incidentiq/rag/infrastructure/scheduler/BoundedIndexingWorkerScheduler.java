package com.incidentiq.rag.infrastructure.scheduler;

import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recovers expired RAG indexing leases and drains pending indexing jobs under bounded concurrency.
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq.rag", name = "enabled", havingValue = "true")
public class BoundedIndexingWorkerScheduler {

    private static final Logger log = LoggerFactory.getLogger(BoundedIndexingWorkerScheduler.class);

    private final ExecuteIndexingUseCase executeUseCase;
    private final RagConfigPort config;
    private final AtomicBoolean polling = new AtomicBoolean(false);
    private final String instanceId = "rag-scheduler-" + UUID.randomUUID().toString().substring(0, 8);

    public BoundedIndexingWorkerScheduler(ExecuteIndexingUseCase executeUseCase, RagConfigPort config) {
        this.executeUseCase = executeUseCase;
        this.config = config;
    }

    @Scheduled(fixedDelayString = "${incidentiq.rag.indexing.poll-interval:2s}")
    public void pollAndRecover() {
        if (!config.isRagEnabled() || !polling.compareAndSet(false, true)) {
            return;
        }
        try {
            int recovered = executeUseCase.recoverExpiredLeases();
            if (recovered > 0) {
                log.info("Recovered {} expired RAG indexing job leases", recovered);
            }
            executeUseCase.processPendingBatch(instanceId);
        } finally {
            polling.set(false);
        }
    }
}
