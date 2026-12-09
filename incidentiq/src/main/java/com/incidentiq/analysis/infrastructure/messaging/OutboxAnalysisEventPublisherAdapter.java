package com.incidentiq.analysis.infrastructure.messaging;

import com.incidentiq.analysis.application.port.out.AnalysisEventPublisherPort;
import com.incidentiq.analysis.domain.event.AnalysisLifecycleDomainEvent;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueAnalysisCompletedCommand;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueAnalysisFailedCommand;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueAnalysisRequestedCommand;
import org.springframework.stereotype.Component;

@Component
public class OutboxAnalysisEventPublisherAdapter implements AnalysisEventPublisherPort {

    private final EnqueueOutboxEventUseCase enqueueOutboxEventUseCase;

    public OutboxAnalysisEventPublisherAdapter(EnqueueOutboxEventUseCase enqueueOutboxEventUseCase) {
        this.enqueueOutboxEventUseCase = enqueueOutboxEventUseCase;
    }

    @Override
    public void publishRequested(AnalysisLifecycleDomainEvent event) {
        enqueueOutboxEventUseCase.enqueueAnalysisRequested(new EnqueueAnalysisRequestedCommand(
                event.jobId(),
                event.incidentId(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.triggerType(),
                event.investigationType(),
                event.provider(),
                event.modelName(),
                event.promptVersion(),
                event.correlationId(),
                event.causationId(),
                event.occurredAt()
        ));
    }

    @Override
    public void publishCompleted(AnalysisLifecycleDomainEvent event) {
        enqueueOutboxEventUseCase.enqueueAnalysisCompleted(new EnqueueAnalysisCompletedCommand(
                event.analysisId(),
                event.jobId(),
                event.incidentId(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.status(),
                event.analysisStatus(),
                event.hypothesisCount() != null ? event.hypothesisCount() : 0,
                event.provider(),
                event.modelName(),
                event.jobVersion(),
                event.correlationId(),
                event.causationId(),
                event.occurredAt()
        ));
    }

    @Override
    public void publishFailed(AnalysisLifecycleDomainEvent event) {
        enqueueOutboxEventUseCase.enqueueAnalysisFailed(new EnqueueAnalysisFailedCommand(
                event.jobId(),
                event.incidentId(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.failureCode(),
                event.attemptCount() != null ? event.attemptCount() : 0,
                event.provider(),
                event.modelName(),
                event.jobVersion(),
                event.correlationId(),
                event.causationId(),
                event.occurredAt()
        ));
    }
}
