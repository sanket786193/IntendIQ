package com.incidentiq.messaging.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ProcessedLogProjection(
        UUID eventId,
        UUID logId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String level,
        String sourceEventId,
        String correlationId,
        String traceId,
        Instant occurredAt,
        Instant processedAt
) {
    public ProcessedLogProjection {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(logId, "logId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        Objects.requireNonNull(environment, "environment must not be null");
        Objects.requireNonNull(level, "level must not be null");
        Objects.requireNonNull(sourceEventId, "sourceEventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(processedAt, "processedAt must not be null");
    }
}
