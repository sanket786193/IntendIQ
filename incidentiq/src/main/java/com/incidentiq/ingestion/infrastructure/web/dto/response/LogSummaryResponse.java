package com.incidentiq.ingestion.infrastructure.web.dto.response;

import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.domain.model.LogLevel;
import java.time.Instant;
import java.util.UUID;

public record LogSummaryResponse(
        UUID id,
        String eventId,
        UUID serviceId,
        String serviceName,
        String environment,
        LogLevel level,
        String message,
        String traceId,
        String correlationId,
        String exceptionType,
        Instant occurredAt,
        Instant ingestedAt
) {
    public static LogSummaryResponse from(LogSummaryResult result) {
        return new LogSummaryResponse(
                result.id(),
                result.eventId(),
                result.serviceId(),
                result.serviceName(),
                result.environment(),
                result.level(),
                result.message(),
                result.traceId(),
                result.correlationId(),
                result.exceptionType(),
                result.occurredAt(),
                result.ingestedAt()
        );
    }
}
