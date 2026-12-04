package com.incidentiq.messaging.infrastructure.metrics;

import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort.QueueStats;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Reports async outbox backlog health without taking down synchronous ingestion readiness
 * when Kafka is temporarily unreachable (marks status detail as {@code DEGRADED} instead).
 */
@Component("outboxBacklog")
public class OutboxBacklogHealthIndicator implements HealthIndicator {

    private final OutboxRepositoryPort outboxRepository;
    private final MessagingProperties properties;
    private final Clock clock;

    public OutboxBacklogHealthIndicator(
            OutboxRepositoryPort outboxRepository,
            MessagingProperties properties,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public Health health() {
        QueueStats stats = outboxRepository.loadQueueStats();
        long oldestAgeSeconds = stats.oldestPendingCreatedAt() == null
                ? 0L
                : Math.max(0L, Duration.between(stats.oldestPendingCreatedAt(), Instant.now(clock)).getSeconds());
        boolean overloaded = stats.pendingCount() >= properties.getOutbox().getBacklogWarningThreshold();
        String state = overloaded ? "DEGRADED" : (properties.isEnabled() ? "HEALTHY" : "DISABLED_ACCUMULATING");

        return Health.up()
                .withDetail("messagingState", state)
                .withDetail("pendingCount", stats.pendingCount())
                .withDetail("processingCount", stats.processingCount())
                .withDetail("failedCount", stats.failedCount())
                .withDetail("oldestPendingAgeSeconds", oldestAgeSeconds)
                .build();
    }
}
