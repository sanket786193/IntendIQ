package com.incidentiq.ingestion.infrastructure.retention;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "incidentiq.ingestion.retention.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class LogRetentionScheduler {

    private final LogRetentionService retentionService;

    public LogRetentionScheduler(LogRetentionService retentionService) {
        this.retentionService = retentionService;
    }

    @Scheduled(fixedDelayString = "${incidentiq.ingestion.retention.fixed-delay:PT1H}")
    public void runCleanup() {
        retentionService.purgeExpiredLogs();
    }
}
