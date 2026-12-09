package com.incidentiq.incident.application.result;

import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentSource;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Bounded, credential-free incident investigation context prepared for Phase 08 AI analysis.
 * Strictly separates verified observed evidence from human-entered hypotheses.
 */
public record IncidentAiContext(
        UUID incidentId,
        String reference,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String environment,
        String title,
        String description,
        IncidentSource source,
        IncidentStatus status,
        IncidentSeverity severity,
        IncidentSeverity originalSeverity,
        Instant firstObservedAt,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant mitigatedAt,
        Instant resolvedAt,
        DetectionContext detection,
        String humanInvestigationSummary,
        String humanSuspectedCause,
        List<EvidenceItem> observedEvidence,
        List<TimelineItem> timeline,
        List<NoteItem> humanNotes,
        List<RelatedIncidentItem> relatedIncidents,
        List<ResolutionItem> historicalResolutions
) {
    public record DetectionContext(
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

    public record EvidenceItem(
            UUID evidenceId,
            IncidentEvidenceType evidenceType,
            String sourceResourceId,
            String sanitizedSummary,
            Instant sourceTimestamp
    ) {
    }

    public record TimelineItem(
            UUID entryId,
            IncidentTimelineEventType eventType,
            String summary,
            Instant occurredAt
    ) {
    }

    public record NoteItem(
            UUID commentId,
            String commentType,
            String sanitizedContent,
            Instant createdAt
    ) {
    }

    public record RelatedIncidentItem(
            UUID incidentId,
            String relationshipType,
            String reason
    ) {
    }

    public record ResolutionItem(
            UUID resolutionId,
            String summary,
            String rootCause,
            RootCauseStatus rootCauseStatus,
            String remediationActions,
            Instant resolvedAt
    ) {
    }
}
