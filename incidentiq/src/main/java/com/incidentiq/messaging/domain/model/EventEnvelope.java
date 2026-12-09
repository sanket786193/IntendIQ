package com.incidentiq.messaging.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Standardized, versioned domain event envelope stored in the transactional outbox
 * and serialized explicitly onto Kafka without unrestricted polymorphic typing.
 */
public record EventEnvelope<T>(
        UUID eventId,
        String eventType,
        int schemaVersion,
        String source,
        String aggregateType,
        UUID aggregateId,
        UUID projectId,
        UUID serviceId,
        String environment,
        Instant occurredAt,
        Instant publishedAt,
        String correlationId,
        UUID causationId,
        String traceId,
        T payload
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final int MAX_BOUNDED_MESSAGE_LENGTH = 2048;

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId must not be null");
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        if (aggregateType == null || aggregateType.isBlank()) {
            throw new IllegalArgumentException("aggregateType must not be blank");
        }
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        Objects.requireNonNull(serviceId, "serviceId must not be null");
        if (environment == null || environment.isBlank()) {
            throw new IllegalArgumentException("environment must not be blank");
        }
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }

    public EventEnvelope<T> withPublishedAt(Instant stamp) {
        return new EventEnvelope<>(
                eventId, eventType, schemaVersion, source, aggregateType, aggregateId,
                projectId, serviceId, environment, occurredAt, stamp,
                correlationId, causationId, traceId, payload
        );
    }

    /**
     * Bounded, sanitized payload carried for {@code LOG_INGESTED} v1 events.
     * Backward-compatible nullable telemetry fields allow rule-based incident detection
     * (HTTP error rate, latency threshold, fingerprinting) without querying log storage.
     */
    public record LogIngestedPayload(
            UUID logId,
            String sourceEventId,
            String level,
            String message,
            String exceptionType,
            String loggerName,
            String topStackFrame,
            String eventCategory,
            String requestId,
            Integer httpStatus,
            Long durationMs,
            Instant occurredAt
    ) {
        public LogIngestedPayload {
            Objects.requireNonNull(logId, "logId must not be null");
            if (sourceEventId == null || sourceEventId.isBlank()) {
                throw new IllegalArgumentException("sourceEventId must not be blank");
            }
            if (level == null || level.isBlank()) {
                throw new IllegalArgumentException("level must not be blank");
            }
            if (message == null || message.isBlank()) {
                throw new IllegalArgumentException("message must not be blank");
            }
            message = message.length() <= MAX_BOUNDED_MESSAGE_LENGTH
                    ? message
                    : message.substring(0, MAX_BOUNDED_MESSAGE_LENGTH);
            if (durationMs != null && durationMs < 0) {
                durationMs = null;
            }
            Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        }

        public LogIngestedPayload(
                UUID logId,
                String sourceEventId,
                String level,
                String message,
                String exceptionType,
                Instant occurredAt
        ) {
            this(logId, sourceEventId, level, message, exceptionType, null, null, null, null, null, null, occurredAt);
        }
    }

    /**
     * Payload emitted to {@code incidentiq.incidents.detected.v1} once per newly created
     * active detection episode (or distinct recovery notification).
     */
    public record IncidentDetectedPayload(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            int ruleRevision,
            String fingerprint,
            String severity,
            String ruleType,
            double observedValue,
            double threshold,
            int windowSeconds,
            List<UUID> evidenceLogIds
    ) {
        public IncidentDetectedPayload {
            Objects.requireNonNull(candidateId, "candidateId must not be null");
            Objects.requireNonNull(episodeId, "episodeId must not be null");
            Objects.requireNonNull(ruleId, "ruleId must not be null");
            if (ruleRevision < 1) {
                throw new IllegalArgumentException("ruleRevision must be >= 1");
            }
            if (fingerprint == null || fingerprint.isBlank()) {
                throw new IllegalArgumentException("fingerprint must not be blank");
            }
            if (severity == null || severity.isBlank()) {
                throw new IllegalArgumentException("severity must not be blank");
            }
            if (ruleType == null || ruleType.isBlank()) {
                throw new IllegalArgumentException("ruleType must not be blank");
            }
            evidenceLogIds = evidenceLogIds == null ? List.of() : List.copyOf(evidenceLogIds);
        }
    }

    /**
     * Typed payload emitted to {@code incidentiq.incidents.created.v1} and
     * {@code incidentiq.incidents.updated.v1} for downstream Phase 08+ consumers.
     */
    public record IncidentLifecyclePayload(
            UUID incidentId,
            String reference,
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
            long version
    ) {
        public IncidentLifecyclePayload {
            Objects.requireNonNull(incidentId, "incidentId must not be null");
            if (reference == null || reference.isBlank()) {
                throw new IllegalArgumentException("reference must not be blank");
            }
            if (severity == null || severity.isBlank()) {
                throw new IllegalArgumentException("severity must not be blank");
            }
            if (status == null || status.isBlank()) {
                throw new IllegalArgumentException("status must not be blank");
            }
            if (source == null || source.isBlank()) {
                throw new IllegalArgumentException("source must not be blank");
            }
        }
    }

    /**
     * Typed payload emitted to {@code incidentiq.analysis.requested.v1} when an investigation job is scheduled.
     */
    public record AnalysisRequestedPayload(
            UUID jobId,
            UUID incidentId,
            String triggerType,
            String investigationType,
            String provider,
            String modelName,
            String promptVersion
    ) {
        public AnalysisRequestedPayload {
            Objects.requireNonNull(jobId, "jobId must not be null");
            Objects.requireNonNull(incidentId, "incidentId must not be null");
            if (triggerType == null || triggerType.isBlank()) {
                throw new IllegalArgumentException("triggerType must not be blank");
            }
            if (investigationType == null || investigationType.isBlank()) {
                throw new IllegalArgumentException("investigationType must not be blank");
            }
        }
    }

    /**
     * Typed payload emitted to {@code incidentiq.analysis.completed.v1} after validated persistence.
     */
    public record AnalysisCompletedPayload(
            UUID analysisId,
            UUID incidentId,
            UUID jobId,
            String status,
            String analysisStatus,
            int hypothesisCount,
            String provider,
            String modelName
    ) {
        public AnalysisCompletedPayload {
            Objects.requireNonNull(analysisId, "analysisId must not be null");
            Objects.requireNonNull(incidentId, "incidentId must not be null");
            Objects.requireNonNull(jobId, "jobId must not be null");
            if (status == null || status.isBlank()) {
                throw new IllegalArgumentException("status must not be blank");
            }
        }
    }

    /**
     * Typed payload emitted to {@code incidentiq.analysis.failed.v1} when an investigation reaches terminal FAILED.
     */
    public record AnalysisFailedPayload(
            UUID jobId,
            UUID incidentId,
            String failureCode,
            int attemptCount,
            String provider,
            String modelName
    ) {
        public AnalysisFailedPayload {
            Objects.requireNonNull(jobId, "jobId must not be null");
            Objects.requireNonNull(incidentId, "incidentId must not be null");
            if (failureCode == null || failureCode.isBlank()) {
                throw new IllegalArgumentException("failureCode must not be blank");
            }
        }
    }

    /**
     * Payload emitted to {@code incidentiq.knowledge.indexing.requested.v1}.
     */
    public record KnowledgeIndexingRequestedPayload(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            int revision,
            String documentType,
            String sourceType
    ) {
        public KnowledgeIndexingRequestedPayload {
            Objects.requireNonNull(documentId, "documentId must not be null");
            Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
            Objects.requireNonNull(indexingJobId, "indexingJobId must not be null");
            if (revision < 1) {
                throw new IllegalArgumentException("revision must be >= 1");
            }
        }
    }

    /**
     * Payload emitted to {@code incidentiq.knowledge.indexing.completed.v1}.
     */
    public record KnowledgeIndexingCompletedPayload(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            int revision,
            int totalChunks,
            String embeddingModelKey
    ) {
        public KnowledgeIndexingCompletedPayload {
            Objects.requireNonNull(documentId, "documentId must not be null");
            Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
            Objects.requireNonNull(indexingJobId, "indexingJobId must not be null");
        }
    }

    /**
     * Payload emitted to {@code incidentiq.knowledge.indexing.failed.v1}.
     */
    public record KnowledgeIndexingFailedPayload(
            UUID documentId,
            UUID documentVersionId,
            UUID indexingJobId,
            int revision,
            String failureCode
    ) {
        public KnowledgeIndexingFailedPayload {
            Objects.requireNonNull(documentId, "documentId must not be null");
            Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
            Objects.requireNonNull(indexingJobId, "indexingJobId must not be null");
            if (failureCode == null || failureCode.isBlank()) {
                throw new IllegalArgumentException("failureCode must not be blank");
            }
        }
    }

    /**
     * Payload emitted to {@code incidentiq.knowledge.deleted.v1}.
     */
    public record KnowledgeDocumentDeletedPayload(
            UUID documentId,
            UUID deletedBy,
            String reason
    ) {
        public KnowledgeDocumentDeletedPayload {
            Objects.requireNonNull(documentId, "documentId must not be null");
        }
    }

    /**
     * Payload emitted for notification lifecycle observability topics.
     */
    public record NotificationEventPayload(
            UUID deliveryId,
            UUID notificationId,
            String channelType,
            String sourceEventType,
            UUID sourceEventId,
            String status,
            String failureCode
    ) {
        public NotificationEventPayload {
            Objects.requireNonNull(deliveryId, "deliveryId must not be null");
            if (channelType == null || channelType.isBlank()) {
                throw new IllegalArgumentException("channelType must not be blank");
            }
            if (status == null || status.isBlank()) {
                throw new IllegalArgumentException("status must not be blank");
            }
        }
    }
}
