package com.incidentiq.ingestion.application.port.in;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only bounded history query port exposed by {@code ingestion} for
 * downstream consumers/rule simulation and incident evidence resolution
 * without leaking internal SQL/repository types.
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

    List<SanitizedEvidenceLog> findSanitizedLogsByIds(UUID projectId, Collection<UUID> logIds);

    List<HistoricalLogSample> findRecentRelevantLogsForAnalysis(
            UUID projectId,
            UUID serviceId,
            String environment,
            Instant startTime,
            Instant endTime,
            String traceId,
            String levelFilter,
            String keyword,
            int maxEvents
    );

    default Optional<SanitizedEvidenceLog> findSanitizedLog(UUID projectId, UUID logId) {
        if (logId == null) {
            return Optional.empty();
        }
        return findSanitizedLogsByIds(projectId, List.of(logId)).stream().findFirst();
    }

    record SanitizedEvidenceLog(
            UUID logId,
            UUID serviceId,
            String environment,
            String level,
            String message,
            String exceptionType,
            String traceId,
            String correlationId,
            Instant occurredAt
    ) {
    }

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
