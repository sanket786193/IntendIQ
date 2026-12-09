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

    void enqueueIncidentLifecycleEvent(EnqueueIncidentLifecycleCommand command);

    void enqueueAnalysisRequested(EnqueueAnalysisRequestedCommand command);

    void enqueueAnalysisCompleted(EnqueueAnalysisCompletedCommand command);

    void enqueueAnalysisFailed(EnqueueAnalysisFailedCommand command);

    void enqueueKnowledgeIndexingRequested(EnqueueKnowledgeIndexingRequestedCommand command);

    void enqueueKnowledgeIndexingCompleted(EnqueueKnowledgeIndexingCompletedCommand command);

    void enqueueKnowledgeIndexingFailed(EnqueueKnowledgeIndexingFailedCommand command);

    void enqueueKnowledgeDocumentDeleted(EnqueueKnowledgeDocumentDeletedCommand command);

    default void enqueueNotificationEvent(EnqueueNotificationEventCommand command) {
    }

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

    record EnqueueIncidentLifecycleCommand(
            String eventType,
            UUID incidentId,
            String reference,
            UUID projectId,
            UUID serviceId,
            String environment,
            String severity,
            String previousSeverity,
            String status,
            String previousStatus,
            String source,
            UUID assignedTo,
            UUID previousAssignedTo,
            UUID detectionCandidateId,
            UUID detectionEpisodeId,
            UUID targetIncidentId,
            Integer reopenCount,
            String reason,
            long aggregateVersion,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueAnalysisRequestedCommand(
            UUID jobId,
            UUID incidentId,
            UUID projectId,
            UUID serviceId,
            String environment,
            String triggerType,
            String investigationType,
            String provider,
            String modelName,
            String promptVersion,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueAnalysisCompletedCommand(
            UUID analysisId,
            UUID jobId,
            UUID incidentId,
            UUID projectId,
            UUID serviceId,
            String environment,
            String status,
            String analysisStatus,
            int hypothesisCount,
            String provider,
            String modelName,
            long jobVersion,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueAnalysisFailedCommand(
            UUID jobId,
            UUID incidentId,
            UUID projectId,
            UUID serviceId,
            String environment,
            String failureCode,
            int attemptCount,
            String provider,
            String modelName,
            long jobVersion,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueKnowledgeIndexingRequestedCommand(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            UUID projectId,
            UUID serviceId,
            String environment,
            int revision,
            String documentType,
            String sourceType,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueKnowledgeIndexingCompletedCommand(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            UUID projectId,
            UUID serviceId,
            String environment,
            int revision,
            int totalChunks,
            String embeddingModelKey,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueKnowledgeIndexingFailedCommand(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            UUID projectId,
            UUID serviceId,
            String environment,
            int revision,
            String failureCode,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueKnowledgeDocumentDeletedCommand(
            UUID documentId,
            UUID projectId,
            UUID serviceId,
            String environment,
            UUID deletedBy,
            String reason,
            long version,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }

    record EnqueueNotificationEventCommand(
            String eventType,
            UUID deliveryId,
            UUID notificationId,
            UUID projectId,
            String channelType,
            String sourceEventType,
            UUID sourceEventId,
            String status,
            String failureCode,
            long eventSequence,
            String correlationId,
            UUID causationId,
            Instant occurredAt
    ) {
    }
}
