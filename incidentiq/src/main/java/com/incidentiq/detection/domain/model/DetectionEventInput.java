package com.incidentiq.detection.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain representation of a sanitized ingested log event evaluated by the detection engine.
 */
public record DetectionEventInput(
        UUID kafkaEventId,
        UUID logId,
        String sourceEventId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String level,
        String message,
        String exceptionType,
        String loggerName,
        String topStackFrame,
        String eventCategory,
        String requestId,
        Integer httpStatus,
        Long durationMs,
        String traceId,
        String correlationId,
        Instant occurredAt
) {
    public DetectionEventInput {
        Objects.requireNonNull(logId, "logId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        Objects.requireNonNull(environment, "environment must not be null");
        Objects.requireNonNull(level, "level must not be null");
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    public String sanitizedSummary() {
        String prefix = exceptionType != null && !exceptionType.isBlank() ? "[" + exceptionType + "] " : "";
        String combined = prefix + message;
        return combined.length() <= 512 ? combined : combined.substring(0, 512);
    }
}
