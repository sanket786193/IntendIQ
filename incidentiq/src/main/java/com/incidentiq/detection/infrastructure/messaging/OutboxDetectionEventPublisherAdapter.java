package com.incidentiq.detection.infrastructure.messaging;

import com.incidentiq.detection.application.port.out.DetectionEventPublisherPort;
import com.incidentiq.detection.domain.event.DetectionEpisodeCreated;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueIncidentDetectedCommand;
import org.springframework.stereotype.Component;

@Component
public class OutboxDetectionEventPublisherAdapter implements DetectionEventPublisherPort {

    private final EnqueueOutboxEventUseCase enqueueOutboxEventUseCase;

    public OutboxDetectionEventPublisherAdapter(EnqueueOutboxEventUseCase enqueueOutboxEventUseCase) {
        this.enqueueOutboxEventUseCase = enqueueOutboxEventUseCase;
    }

    @Override
    public void publishIncidentDetected(DetectionEpisodeCreated event) {
        enqueueOutboxEventUseCase.enqueueIncidentDetected(new EnqueueIncidentDetectedCommand(
                event.candidateId(),
                event.episodeId(),
                event.ruleId(),
                event.ruleRevision(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.fingerprint(),
                event.severity(),
                event.ruleType(),
                event.observedValue(),
                event.threshold(),
                event.windowSeconds(),
                event.evidenceLogIds(),
                event.correlationId(),
                event.traceId(),
                event.detectedAt()
        ));
    }
}
