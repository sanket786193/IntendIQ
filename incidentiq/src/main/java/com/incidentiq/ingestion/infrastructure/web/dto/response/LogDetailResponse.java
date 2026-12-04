package com.incidentiq.ingestion.infrastructure.web.dto.response;

import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.domain.model.LogLevel;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LogDetailResponse(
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
    public static LogDetailResponse from(LogDetailResult result) {
        return new LogDetailResponse(
                result.id(),
                result.eventId(),
                result.projectId(),
                result.serviceId(),
                result.serviceName(),
                result.environment(),
                result.level(),
                result.message(),
                result.loggerName(),
                result.threadName(),
                result.traceId(),
                result.spanId(),
                result.correlationId(),
                result.exceptionType(),
                result.stackTrace(),
                result.attributes(),
                result.serviceVersion(),
                result.occurredAt(),
                result.ingestedAt()
        );
    }
}
