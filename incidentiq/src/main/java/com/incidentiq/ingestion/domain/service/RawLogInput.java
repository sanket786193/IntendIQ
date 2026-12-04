package com.incidentiq.ingestion.domain.service;

import java.util.Map;

public record RawLogInput(
        String eventId,
        String level,
        String message,
        String loggerName,
        String threadName,
        String traceId,
        String spanId,
        String correlationId,
        String exceptionType,
        String stackTrace,
        String serviceVersion,
        String occurredAt,
        Map<String, Object> attributes
) {
}
