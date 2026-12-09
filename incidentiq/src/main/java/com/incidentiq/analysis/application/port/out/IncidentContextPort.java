package com.incidentiq.analysis.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Outbound port decoupling analysis context assembly from external module adapters.
 */
public interface IncidentContextPort {

    IncidentSnapshot loadIncidentSnapshot(UUID projectId, UUID incidentId);

    Optional<ServiceSnapshot> loadServiceSnapshot(UUID projectId, UUID serviceId);

    Optional<DetectionRuleSnapshot> loadDetectionRule(UUID projectId, UUID ruleId);

    List<LogSample> loadRelevantLogs(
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

    List<LogSample> loadLogsByIds(UUID projectId, List<UUID> logIds);

    record IncidentSnapshot(
            UUID incidentId,
            String reference,
            UUID projectId,
            UUID serviceId,
            String serviceName,
            String environment,
            String title,
            String description,
            String source,
            String status,
            String severity,
            String originalSeverity,
            Instant firstObservedAt,
            Instant createdAt,
            Instant acknowledgedAt,
            Instant mitigatedAt,
            Instant resolvedAt,
            DetectionSnapshot detection,
            String humanInvestigationSummary,
            String humanSuspectedCause,
            List<AttachedEvidence> attachedEvidence,
            List<TimelineEntry> timeline,
            List<HumanNote> humanNotes,
            List<ResolutionSnapshot> resolutions
    ) {
    }

    record DetectionSnapshot(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            String ruleType,
            String fingerprint,
            String detectionReason,
            Double observedValue,
            Double configuredThreshold,
            Integer windowSeconds,
            Instant recoveredAt,
            String recoveryReason
    ) {
    }

    record AttachedEvidence(
            UUID evidenceId,
            String evidenceType,
            String sourceResourceId,
            String sanitizedSummary,
            Instant sourceTimestamp
    ) {
    }

    record TimelineEntry(
            UUID entryId,
            String eventType,
            String summary,
            Instant occurredAt
    ) {
    }

    record HumanNote(
            UUID commentId,
            String commentType,
            String sanitizedContent,
            Instant createdAt
    ) {
    }

    record ResolutionSnapshot(
            UUID resolutionId,
            String summary,
            String rootCause,
            String rootCauseStatus,
            String remediationActions,
            Instant resolvedAt
    ) {
    }

    record ServiceSnapshot(
            UUID serviceId,
            String name,
            String environment,
            String technologyStack,
            String serviceVersion,
            String status
    ) {
    }

    record DetectionRuleSnapshot(
            UUID ruleId,
            String name,
            String description,
            String ruleType,
            int windowSeconds,
            String severity,
            int revision
    ) {
    }

    record LogSample(
            UUID logId,
            String level,
            String message,
            String exceptionType,
            String topStackFrame,
            String eventCategory,
            Integer httpStatus,
            Long durationMs,
            String traceId,
            String correlationId,
            Instant occurredAt
    ) {
    }
}
