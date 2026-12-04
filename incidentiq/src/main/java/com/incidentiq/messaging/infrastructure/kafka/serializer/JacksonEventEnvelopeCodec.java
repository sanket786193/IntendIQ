package com.incidentiq.messaging.infrastructure.kafka.serializer;

import com.incidentiq.messaging.application.port.out.EventEnvelopeCodecPort;
import com.incidentiq.messaging.domain.exception.InvalidEventEnvelopeException;
import com.incidentiq.messaging.domain.model.EventEnvelope;
import com.incidentiq.messaging.domain.model.EventEnvelope.IncidentDetectedPayload;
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

    public JacksonEventEnvelopeCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.logIngestedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, LogIngestedPayload.class);
        this.incidentDetectedEnvelopeType = objectMapper.getTypeFactory()
                .constructParametricType(EventEnvelope.class, IncidentDetectedPayload.class);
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
