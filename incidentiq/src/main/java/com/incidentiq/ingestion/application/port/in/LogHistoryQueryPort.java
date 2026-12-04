package com.incidentiq.ingestion.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only bounded history query port exposed by {@code ingestion} for
 * downstream consumers/rule simulation without leaking internal SQL/repository types.
 */
public interface LogHistoryQueryPort {

    List<HistoricalLogSample> findBoundedLogsForSimulation(
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant startTime,
            Instant endTime,
            int maxEvents
    );

    record HistoricalLogSample(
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
            Instant occurredAt
    ) {
    }
}
