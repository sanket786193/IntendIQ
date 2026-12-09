package com.incidentiq.messaging.infrastructure.metrics;

import com.incidentiq.messaging.application.port.out.OutboxRepositoryPort;
import com.incidentiq.reliability.infrastructure.backpressure.BackpressureCoordinatorAdapter;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Registers outbox pending backlog signals into the reliability backpressure coordinator
 * while respecting modular monolith boundaries.
 */
@Component
public class OutboxBackpressureBridge {

    private final OutboxRepositoryPort outboxRepository;
    private final ObjectProvider<BackpressureCoordinatorAdapter> backpressureProvider;

    public OutboxBackpressureBridge(
            OutboxRepositoryPort outboxRepository,
            ObjectProvider<BackpressureCoordinatorAdapter> backpressureProvider
    ) {
        this.outboxRepository = outboxRepository;
        this.backpressureProvider = backpressureProvider;
    }

    @PostConstruct
    void register() {
        BackpressureCoordinatorAdapter coordinator = backpressureProvider.getIfAvailable();
        if (coordinator != null) {
            coordinator.registerBacklogSupplier("outbox", () -> outboxRepository.loadQueueStats().pendingCount());
        }
    }
}
