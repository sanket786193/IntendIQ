package com.incidentiq.messaging.application.service;

import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
import com.incidentiq.messaging.domain.exception.UnsupportedEventSchemaException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventType;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class EventEnvelopeValidator {

    private static final Set<String> VALID_LEVELS = Set.of("TRACE", "DEBUG", "INFO", "WARN", "ERROR", "FATAL");

    public void validateRawSize(String rawJson, int maxEventBytes) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new InvalidEventEnvelopeException("Event payload must not be blank");
        }
        int bytes = rawJson.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > maxEventBytes) {
            throw new InvalidEventEnvelopeException(
                    "Event payload size " + bytes + " bytes exceeds maximum allowed " + maxEventBytes
            );
        }
    }

    public void validateEnvelope(EventEnvelope<?> envelope) {
        if (envelope == null) {
            throw new InvalidEventEnvelopeException("Event envelope must not be null");
        }
        if (envelope.schemaVersion() != EventEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedEventSchemaException(envelope.eventType(), envelope.schemaVersion());
        }
        try {
            EventType.fromString(envelope.eventType());
        } catch (IllegalArgumentException ex) {
            throw new UnsupportedEventSchemaException(envelope.eventType(), envelope.schemaVersion());
        }
        if (envelope.correlationId() != null && envelope.correlationId().length() > 128) {
            throw new InvalidEventEnvelopeException("correlationId exceeds 128 characters");
        }
        if (envelope.traceId() != null && envelope.traceId().length() > 64) {
            throw new InvalidEventEnvelopeException("traceId exceeds 64 characters");
        }
        if (envelope.payload() instanceof EventEnvelope.LogIngestedPayload payload) {
            if (!VALID_LEVELS.contains(payload.level())) {
                throw new InvalidEventEnvelopeException("Unsupported log level in payload: " + payload.level());
            }
            if (!envelope.aggregateId().equals(payload.logId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.logId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.IncidentDetectedPayload incidentPayload) {
            if (!envelope.aggregateId().equals(incidentPayload.episodeId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.episodeId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.IncidentLifecyclePayload lifecyclePayload) {
            if (!envelope.aggregateId().equals(lifecyclePayload.incidentId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.incidentId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.AnalysisRequestedPayload analysisReq) {
            if (!envelope.aggregateId().equals(analysisReq.jobId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.jobId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.AnalysisCompletedPayload analysisCompleted) {
            if (!envelope.aggregateId().equals(analysisCompleted.jobId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.jobId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.AnalysisFailedPayload analysisFailed) {
            if (!envelope.aggregateId().equals(analysisFailed.jobId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.jobId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.KnowledgeIndexingRequestedPayload kReq) {
            if (!envelope.aggregateId().equals(kReq.documentId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.documentId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.KnowledgeIndexingCompletedPayload kComp) {
            if (!envelope.aggregateId().equals(kComp.documentId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.documentId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.KnowledgeIndexingFailedPayload kFail) {
            if (!envelope.aggregateId().equals(kFail.documentId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.documentId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.KnowledgeDocumentDeletedPayload kDel) {
            if (!envelope.aggregateId().equals(kDel.documentId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.documentId");
            }
        } else if (envelope.payload() instanceof EventEnvelope.NotificationEventPayload notif) {
            if (!envelope.aggregateId().equals(notif.deliveryId())) {
                throw new InvalidEventEnvelopeException("aggregateId must match payload.deliveryId");
            }
        }
    }
}
