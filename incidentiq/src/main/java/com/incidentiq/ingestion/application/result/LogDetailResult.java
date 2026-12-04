package com.incidentiq.ingestion.application.result;

import com.incidentiq.ingestion.domain.model.LogLevel;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LogDetailResult(
        UUID id,
        String eventId,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String environment,
        LogLevel level,
        String message,
        String loggerName,
        String threadName,
        String traceId,
        String spanId,
        String correlationId,
        String exceptionType,
        String stackTrace,
        Map<String, Object> attributes,
        String serviceVersion,
        Instant occurredAt,
        Instant ingestedAt
) {
}
