package com.incidentiq.messaging.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Standardized, versioned domain event envelope stored in the transactional outbox
 * and serialized explicitly onto Kafka without unrestricted polymorphic typing.
 */
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int schemaVersion,
        String source,
        String aggregateType,
        UUID aggregateId,
        UUID projectId,
        UUID serviceId,
        String environment,
        Instant occurredAt,
        Instant publishedAt,
        String correlationId,
        UUID causationId,
        String traceId,
        T payload
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final int MAX_BOUNDED_MESSAGE_LENGTH = 2048;

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId must not be null");
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new IllegalArgumentException("aggregateType must not be blank");
        }
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        if (environment == null || environment.isBlank()) {
            throw new IllegalArgumentException("environment must not be blank");
        }
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }

    public EventEnvelope<T> withPublishedAt(Instant stamp) {
        return new EventEnvelope<>(
                eventId, eventType, schemaVersion, source, aggregateType, aggregateId,
                projectId, serviceId, environment, occurredAt, stamp,
                correlationId, causationId, traceId, payload
        );
    }

    /**
     * Bounded, sanitized payload carried for {@code LOG_INGESTED} v1 events.
     * Backward-compatible nullable telemetry fields allow rule-based incident detection
     * (HTTP error rate, latency threshold, fingerprinting) without querying log storage.
     */
    public record LogIngestedPayload(
            UUID logId,
            String sourceEventId,
            String level,
            String message,
            String exceptionType,
            String loggerName,
            String topStackFrame,
            String eventCategory,
            String requestId,
            Integer httpStatus,
            Long durationMs,
            Instant occurredAt
    ) {
        public LogIngestedPayload {
            Objects.requireNonNull(logId, "logId must not be null");
            if (sourceEventId == null || sourceEventId.isBlank()) {
                throw new IllegalArgumentException("sourceEventId must not be blank");
            }
            if (level == null || level.isBlank()) {
                throw new IllegalArgumentException("level must not be blank");
            }
            if (message == null || message.isBlank()) {
                throw new IllegalArgumentException("message must not be blank");
            }
            message = message.length() <= MAX_BOUNDED_MESSAGE_LENGTH
                    ? message
                    : message.substring(0, MAX_BOUNDED_MESSAGE_LENGTH);
            if (durationMs != null && durationMs < 0) {
                durationMs = null;
            }
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        }

        public LogIngestedPayload(
                UUID logId,
                String sourceEventId,
                String level,
                String message,
                String exceptionType,
                Instant occurredAt
        ) {
            this(logId, sourceEventId, level, message, exceptionType, null, null, null, null, null, null, occurredAt);
        }
    }

    /**
     * Payload emitted to {@code incidentiq.incidents.detected.v1} once per newly created
     * active detection episode (or distinct recovery notification).
     */
    public record IncidentDetectedPayload(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            int ruleRevision,
            String fingerprint,
            String severity,
            String ruleType,
            double observedValue,
            double threshold,
            int windowSeconds,
            List<UUID> evidenceLogIds
    ) {
        public IncidentDetectedPayload {
            Objects.requireNonNull(candidateId, "candidateId must not be null");
            Objects.requireNonNull(episodeId, "episodeId must not be null");
            Objects.requireNonNull(ruleId, "ruleId must not be null");
            if (ruleRevision < 1) {
                throw new IllegalArgumentException("ruleRevision must be >= 1");
            }
            if (fingerprint == null || fingerprint.isBlank()) {
                throw new IllegalArgumentException("fingerprint must not be blank");
            }
            if (severity == null || severity.isBlank()) {
                throw new IllegalArgumentException("severity must not be blank");
            }
            if (ruleType == null || ruleType.isBlank()) {
                throw new IllegalArgumentException("ruleType must not be blank");
            }
            evidenceLogIds = evidenceLogIds == null ? List.of() : List.copyOf(evidenceLogIds);
        }
    }
}
