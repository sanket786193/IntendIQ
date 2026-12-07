package com.incidentiq.messaging.application.port.out;

import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisFailedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.AnalysisRequestedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentLifecyclePayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingCompletedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingFailedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.KnowledgeIndexingRequestedPayload;
import com.incidentiq.messaging.domain.model.EventEnvelope.LogIngestedPayload;
import java.time.Instant;
import java.util.UUID;

public interface EventEnvelopeCodecPort {

    String serialize(EventEnvelope<?> envelope);

    String serializeWithPublishedAt(String rawEnvelopeJson, Instant publishedAt);

    EventEnvelope<LogIngestedPayload> deserializeLogIngested(String rawJson);

    EventEnvelope<IncidentDetectedPayload> deserializeIncidentDetected(String rawJson);

    EventEnvelope<IncidentLifecyclePayload> deserializeIncidentLifecycle(String rawJson);

    EventEnvelope<AnalysisRequestedPayload> deserializeAnalysisRequested(String rawJson);

    default EventEnvelope<AnalysisCompletedPayload> deserializeAnalysisCompleted(String rawJson) {
        throw new UnsupportedOperationException("deserializeAnalysisCompleted not implemented");
    }

    default EventEnvelope<AnalysisFailedPayload> deserializeAnalysisFailed(String rawJson) {
        throw new UnsupportedOperationException("deserializeAnalysisFailed not implemented");
    }

    EventEnvelope<KnowledgeIndexingRequestedPayload> deserializeKnowledgeIndexingRequested(String rawJson);

    default EventEnvelope<KnowledgeIndexingCompletedPayload> deserializeKnowledgeIndexingCompleted(String rawJson) {
        throw new UnsupportedOperationException("deserializeKnowledgeIndexingCompleted not implemented");
    }

    default EventEnvelope<KnowledgeIndexingFailedPayload> deserializeKnowledgeIndexingFailed(String rawJson) {
        throw new UnsupportedOperationException("deserializeKnowledgeIndexingFailed not implemented");
    }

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
