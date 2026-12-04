package com.incidentiq.ingestion.infrastructure.web.dto.request;

import java.util.Map;

public record IngestLogRequest(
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
    @Override
    public String toString() {
        return "IngestLogRequest{eventId='" + eventId + "', level='" + level + "'}";
    }
}
