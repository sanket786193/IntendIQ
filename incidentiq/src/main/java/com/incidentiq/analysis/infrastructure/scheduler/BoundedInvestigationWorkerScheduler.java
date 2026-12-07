package com.incidentiq.analysis.infrastructure.scheduler;

import com.incidentiq.analysis.application.port.in.ExecuteInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Recovers expired worker leases after restarts/crashes and polls pending
 * {@code QUEUED}/{@code RETRY_SCHEDULED} jobs under bounded concurrency.
 */
@Component
@EnableScheduling
@ConditionalOnProperty(prefix = "incidentiq.ai", name = "enabled", havingValue = "true")
public class BoundedInvestigationWorkerScheduler {

    private static final Logger log = LoggerFactory.getLogger(BoundedInvestigationWorkerScheduler.class);

    private final ExecuteInvestigationUseCase executeUseCase;
    private final AnalysisConfigPort config;
    private final AtomicBoolean polling = new AtomicBoolean(false);
    private final String instanceId = "ai-scheduler-" + UUID.randomUUID().toString().substring(0, 8);

    public BoundedInvestigationWorkerScheduler(
            ExecuteInvestigationUseCase executeUseCase,
            AnalysisConfigPort config
    ) {
        this.executeUseCase = executeUseCase;
        this.config = config;
    }

    @Scheduled(fixedDelayString = "${incidentiq.ai.jobs.poll-interval:1s}")
    public void pollAndRecover() {
        if (!config.isAiEnabled() || !polling.compareAndSet(false, true)) {
            return;
        }
        try {
            int recovered = executeUseCase.recoverExpiredLeases();
            if (recovered > 0) {
                log.info("Recovered {} expired AI investigation job leases", recovered);
            }
            executeUseCase.processPendingBatch(instanceId);
        } finally {
            polling.set(false);
        }
    }
}
