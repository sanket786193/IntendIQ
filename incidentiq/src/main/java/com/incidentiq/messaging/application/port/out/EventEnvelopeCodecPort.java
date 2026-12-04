package com.incidentiq.messaging.application.port.out;

import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import java.time.Instant;
import java.util.UUID;

public interface EventEnvelopeCodecPort {

    String serialize(EventEnvelope<?> envelope);

    String serializeWithPublishedAt(String rawEnvelopeJson, Instant publishedAt);

    EventEnvelope<LogIngestedPayload> deserializeLogIngested(String rawJson);

    EventEnvelope<IncidentDetectedPayload> deserializeIncidentDetected(String rawJson);

    ParsedEnvelopeHeader peekHeader(String rawJson);

    record ParsedEnvelopeHeader(
            UUID eventId,
            String eventType,
            int schemaVersion,
            String correlationId,
            String traceId
    ) {
    }
}
