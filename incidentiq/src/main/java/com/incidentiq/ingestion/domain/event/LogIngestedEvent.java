package com.incidentiq.ingestion.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Bounded, sanitized domain event raised inside a log ingestion database transaction.
 */
public record LogIngestedEvent(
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
        Instant occurredAt,
        Instant ingestedAt
) {
    public LogIngestedEvent(
            UUID logId,
            String sourceEventId,
            UUID projectId,
            UUID serviceId,
            String environment,
            String level,
            String message,
            String exceptionType,
            String traceId,
            String correlationId,
            Instant occurredAt,
            Instant ingestedAt
    ) {
        this(
                logId, sourceEventId, projectId, serviceId, environment, level, message,
                exceptionType, null, null, null, null, null, null, traceId, correlationId, occurredAt, ingestedAt
        );
    }
}
