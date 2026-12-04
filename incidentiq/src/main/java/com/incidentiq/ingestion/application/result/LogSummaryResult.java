package com.incidentiq.ingestion.application.result;

import com.incidentiq.ingestion.domain.model.LogLevel;
import java.time.Instant;
import java.util.UUID;

public record LogSummaryResult(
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
}
