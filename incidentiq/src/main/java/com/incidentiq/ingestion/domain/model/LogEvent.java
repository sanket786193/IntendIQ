package com.incidentiq.ingestion.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable normalized and sanitized structured log event domain entity.
 * Ownership ({@code projectId}, {@code serviceId}, {@code environment}) is always
 * derived from the authenticated service principal, never from caller payloads.
 */
public record LogEvent(
        UUID id,
        EventId eventId,
        UUID projectId,
        UUID serviceId,
        String environment,
        LogLevel level,
        String message,
        String loggerName,
        String threadName,
        TraceId traceId,
        SpanId spanId,
        CorrelationId correlationId,
        String exceptionType,
        String stackTrace,
        LogAttributes attributes,
        String serviceVersion,
        String contentFingerprint,
        Instant occurredAt,
        Instant ingestedAt
) {
    public LogEvent {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        Objects.requireNonNull(environment, "environment must not be null");
        Objects.requireNonNull(level, "level must not be null");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
        attributes = attributes == null ? LogAttributes.EMPTY : attributes;
        Objects.requireNonNull(contentFingerprint, "contentFingerprint must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(ingestedAt, "ingestedAt must not be null");
    }
}
