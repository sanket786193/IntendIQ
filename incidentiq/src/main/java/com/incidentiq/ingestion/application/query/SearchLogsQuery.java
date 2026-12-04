package com.incidentiq.ingestion.application.query;

import com.incidentiq.ingestion.domain.model.LogLevel;
import java.time.Instant;
import java.util.UUID;

public record SearchLogsQuery(
        UUID projectId,
        UUID actingUserId,
        UUID serviceId,
        LogLevel level,
        String environment,
        Instant startTime,
        Instant endTime,
        String traceId,
        String correlationId,
        String messageKeyword,
        String cursor,
        int limit
) {
}
