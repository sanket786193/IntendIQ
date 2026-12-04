package com.incidentiq.messaging.application.handler;

import com.incidentiq.messaging.application.port.out.ProcessedLogProjectionRepositoryPort;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import com.incidentiq.messaging.domain.model.EventType;
import com.incidentiq.messaging.domain.model.ProcessedLogProjection;
import org.springframework.stereotype.Component;

/**
 * Lightweight Phase 05 downstream consumer handler projecting validated
 * {@code LOG_INGESTED} v1 events into {@code processed_log_projections}.
 * Future phases will add separate consumer groups for incident detection and AI analysis.
 */
@Component
public class LogIngestedEventHandler implements EventHandler<LogIngestedPayload> {

    private final ProcessedLogProjectionRepositoryPort projectionRepository;

    public LogIngestedEventHandler(ProcessedLogProjectionRepositoryPort projectionRepository) {
        this.projectionRepository = projectionRepository;
    }

    @Override
    public boolean supports(String eventType, int schemaVersion) {
        return EventType.LOG_INGESTED.name().equals(eventType)
                && schemaVersion == EventEnvelope.CURRENT_SCHEMA_VERSION;
    }

    @Override
    public Class<LogIngestedPayload> payloadType() {
        return LogIngestedPayload.class;
    }

    @Override
    public void handle(EventEnvelope<LogIngestedPayload> envelope, EventContext context) {
        LogIngestedPayload payload = envelope.payload();
        ProcessedLogProjection projection = new ProcessedLogProjection(
                envelope.eventId(),
                payload.logId(),
                envelope.projectId(),
                envelope.serviceId(),
                envelope.environment(),
                payload.level(),
                payload.sourceEventId(),
                envelope.correlationId(),
                envelope.traceId(),
                payload.occurredAt(),
                context.receivedAt()
        );
        projectionRepository.saveProjection(projection);
    }
}
