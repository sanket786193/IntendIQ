package com.incidentiq.messaging.infrastructure.kafka.serializer;

import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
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
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Explicit non-polymorphic JSON codec using Jackson 3 {@link ObjectMapper}.
 * Never uses {@code @class} or Java default typing.
 */
@Component
public class JacksonEventEnvelopeCodec implements EventEnvelopeCodecPort {

    private final ObjectMapper objectMapper;
    private final JavaType logIngestedEnvelopeType;
    private final JavaType incidentDetectedEnvelopeType;
    private final JavaType incidentLifecycleEnvelopeType;
    private final JavaType analysisRequestedEnvelopeType;
    private final JavaType analysisCompletedEnvelopeType;
    private final JavaType analysisFailedEnvelopeType;
    private final JavaType knowledgeIndexingRequestedEnvelopeType;
    private final JavaType knowledgeIndexingCompletedEnvelopeType;
    private final JavaType knowledgeIndexingFailedEnvelopeType;

    public JacksonEventEnvelopeCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.logIngestedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, LogIngestedPayload.class);
        this.incidentDetectedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, IncidentDetectedPayload.class);
        this.incidentLifecycleEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, IncidentLifecyclePayload.class);
        this.analysisRequestedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, AnalysisRequestedPayload.class);
        this.analysisCompletedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, AnalysisCompletedPayload.class);
        this.analysisFailedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, AnalysisFailedPayload.class);
        this.knowledgeIndexingRequestedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, KnowledgeIndexingRequestedPayload.class);
        this.knowledgeIndexingCompletedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, KnowledgeIndexingCompletedPayload.class);
        this.knowledgeIndexingFailedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, KnowledgeIndexingFailedPayload.class);
    }

    @Override
    public String serialize(EventEnvelope<?> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JacksonException ex) {
            throw new InvalidEventEnvelopeException("Failed to serialize event envelope", ex);
        }
    }

    @Override
    public String serializeWithPublishedAt(String rawEnvelopeJson, Instant publishedAt) {
        try {
            JsonNode tree = objectMapper.readTree(rawEnvelopeJson);
            if (!(tree instanceof ObjectNode objectNode)) {
                throw new InvalidEventEnvelopeException("Event envelope must be a JSON object");
            }
            objectNode.put("publishedAt", publishedAt.toString());
            return objectMapper.writeValueAsString(objectNode);
        } catch (JacksonException ex) {
            throw new InvalidEventEnvelopeException("Failed to enrich publishedAt timestamp on event envelope", ex);
        }
    }

    @Override
    public EventEnvelope<LogIngestedPayload> deserializeLogIngested(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, logIngestedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed LOG_INGESTED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<IncidentDetectedPayload> deserializeIncidentDetected(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, incidentDetectedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed INCIDENT_DETECTED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<IncidentLifecyclePayload> deserializeIncidentLifecycle(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, incidentLifecycleEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed INCIDENT_LIFECYCLE event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<AnalysisRequestedPayload> deserializeAnalysisRequested(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, analysisRequestedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed ANALYSIS_REQUESTED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<AnalysisCompletedPayload> deserializeAnalysisCompleted(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, analysisCompletedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed ANALYSIS_COMPLETED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<AnalysisFailedPayload> deserializeAnalysisFailed(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, analysisFailedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed ANALYSIS_FAILED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<KnowledgeIndexingRequestedPayload> deserializeKnowledgeIndexingRequested(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, knowledgeIndexingRequestedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed KNOWLEDGE_INDEXING_REQUESTED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<KnowledgeIndexingCompletedPayload> deserializeKnowledgeIndexingCompleted(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, knowledgeIndexingCompletedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed KNOWLEDGE_INDEXING_COMPLETED event envelope JSON", ex);
        }
    }

    @Override
    public EventEnvelope<KnowledgeIndexingFailedPayload> deserializeKnowledgeIndexingFailed(String rawJson) {
        try {
            return objectMapper.readValue(rawJson, knowledgeIndexingFailedEnvelopeType);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Malformed KNOWLEDGE_INDEXING_FAILED event envelope JSON", ex);
        }
    }

    @Override
    public ParsedEnvelopeHeader peekHeader(String rawJson) {
        try {
            JsonNode node = objectMapper.readTree(rawJson);
            if (node == null || !node.isObject()) {
                throw new InvalidEventEnvelopeException("Event envelope must be a JSON object");
            }
            UUID eventId = parseUuid(node, "eventId");
            String eventType = textOrThrow(node, "eventType");
            JsonNode versionNode = node.get("schemaVersion");
            if (versionNode == null || !versionNode.canConvertToInt()) {
                throw new InvalidEventEnvelopeException("Missing or invalid schemaVersion");
            }
            int schemaVersion = versionNode.asInt();
            String correlationId = nullableText(node, "correlationId");
            String traceId = nullableText(node, "traceId");
            return new ParsedEnvelopeHeader(eventId, eventType, schemaVersion, correlationId, traceId);
        } catch (JacksonException | IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Failed to inspect event envelope metadata", ex);
        }
    }

    private UUID parseUuid(JsonNode node, String field) {
        String raw = textOrThrow(node, field);
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidEventEnvelopeException("Invalid UUID in field " + field);
        }
    }

    private String textOrThrow(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull() || child.asText().isBlank()) {
            throw new InvalidEventEnvelopeException("Missing required field " + field);
        }
        return child.asText();
    }

    private String nullableText(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        String val = child.asText();
        return val.isBlank() ? null : val;
    }
}
