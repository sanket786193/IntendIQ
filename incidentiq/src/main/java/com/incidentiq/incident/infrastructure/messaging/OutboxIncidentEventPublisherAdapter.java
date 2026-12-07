package com.incidentiq.incident.infrastructure.messaging;

import com.incidentiq.incident.application.port.out.IncidentEventPublisherPort;
import com.incidentiq.incident.domain.event.IncidentLifecycleDomainEvent;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueIncidentLifecycleCommand;
import org.springframework.stereotype.Component;

@Component
public class OutboxIncidentEventPublisherAdapter implements IncidentEventPublisherPort {

    private final EnqueueOutboxEventUseCase enqueueOutboxEventUseCase;

    public OutboxIncidentEventPublisherAdapter(EnqueueOutboxEventUseCase enqueueOutboxEventUseCase) {
        this.enqueueOutboxEventUseCase = enqueueOutboxEventUseCase;
    }

    @Override
    public void publishLifecycleEvent(IncidentLifecycleDomainEvent event) {
        enqueueOutboxEventUseCase.enqueueIncidentLifecycleEvent(new EnqueueIncidentLifecycleCommand(
                event.eventType(),
                event.incidentId(),
                event.reference(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.severity(),
                event.previousSeverity(),
                event.status(),
                event.previousStatus(),
                event.source(),
                event.assignedTo(),
                event.previousAssignedTo(),
                event.detectionCandidateId(),
                event.detectionEpisodeId(),
                event.targetIncidentId(),
                event.reopenCount(),
                event.reason(),
                event.aggregateVersion(),
                event.correlationId(),
                event.causationId(),
                event.occurredAt()
        ));
    }
}
