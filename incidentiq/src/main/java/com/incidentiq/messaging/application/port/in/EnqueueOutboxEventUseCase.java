package com.incidentiq.messaging.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Cross-module inbound port for atomically enqueueing domain events into the
 * transactional outbox inside the caller's PostgreSQL transaction.
 */
public interface EnqueueOutboxEventUseCase {

    default void enqueue(EnqueueLogIngestedCommand command) {
        if (command != null) {
            enqueueLogIngestedBatch(List.of(command));
        }
    }

    void enqueueLogIngestedBatch(List<EnqueueLogIngestedCommand> commands);

    void enqueueIncidentDetected(EnqueueIncidentDetectedCommand command);

    record EnqueueLogIngestedCommand(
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
        public EnqueueLogIngestedCommand(
                UUID logId,
                String sourceEventId,
                UUID projectId,
                UUID serviceId,
                String environment,
                String level,
                String message,
                String exceptionType,
                String traceId,
                String correlationId,
                Instant occurredAt
        ) {
            this(
                    logId, sourceEventId, projectId, serviceId, environment, level, message,
                    exceptionType, null, null, null, null, null, null, traceId, correlationId, occurredAt
            );
        }
    }

    record EnqueueIncidentDetectedCommand(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            int ruleRevision,
            UUID projectId,
            UUID serviceId,
            String environment,
            String fingerprint,
            String severity,
            String ruleType,
            double observedValue,
            double threshold,
            int windowSeconds,
            List<UUID> evidenceLogIds,
            String correlationId,
            String traceId,
            Instant detectedAt
    ) {
    }
}
