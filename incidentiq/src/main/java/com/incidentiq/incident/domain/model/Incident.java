package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.IncidentAlreadyResolvedException;
import com.incidentiq.incident.domain.exception.InvalidIncidentAssignmentException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.exception.InvalidIncidentMergeException;
import com.incidentiq.incident.domain.exception.InvalidIncidentReopenException;
import com.incidentiq.incident.domain.exception.InvalidIncidentTransitionException;
import com.incidentiq.incident.domain.exception.InvalidResolutionException;
import com.incidentiq.incident.domain.service.IncidentTextSanitizer;
import com.incidentiq.incident.domain.state.IncidentTransitionPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Rich domain aggregate root encapsulating production incident identity,
 * lifecycle state transitions, severity adjustments, assignment, and recovery metadata.
 * Framework-independent (no JPA, Spring, or Kafka dependencies).
 */
public final class Incident {

    private final IncidentId id;
    private final UUID projectId;
    private final UUID serviceId;
    private final String incidentReference;
    private String title;
    private String description;
    private final IncidentSource source;
    private IncidentStatus status;
    private IncidentSeverity severity;
    private final IncidentSeverity originalSeverity;
    private final String environment;
    private UUID assignedTo;
    private final UUID primaryDetectionCandidateId;
    private final UUID primaryDetectionEpisodeId;
    private final String fingerprint;
    private final UUID detectionRuleId;
    private final String detectionRuleType;
    private final Double detectionObservedValue;
    private final Double detectionThreshold;
    private final Integer detectionWindowSeconds;
    private Instant detectionRecoveredAt;
    private String detectionRecoveryReason;
    private String investigationSummary;
    private String suspectedCause;
    private String mitigationSummary;
    private UUID mergedIntoIncidentId;
    private final String manualIdempotencyKey;
    private final Instant firstObservedAt;
    private final Instant createdAt;
    private Instant acknowledgedAt;
    private UUID acknowledgedBy;
    private Instant investigationStartedAt;
    private Instant mitigatedAt;
    private Instant resolvedAt;
    private Instant lastActivityAt;
    private int reopenCount;
    private final UUID createdBy;
    private Instant updatedAt;
    private final long version;

    public Incident(
            IncidentId id,
            UUID projectId,
            UUID serviceId,
            String incidentReference,
            String title,
            String description,
            IncidentSource source,
            IncidentStatus status,
            IncidentSeverity severity,
            IncidentSeverity originalSeverity,
            String environment,
            UUID assignedTo,
            UUID primaryDetectionCandidateId,
            UUID primaryDetectionEpisodeId,
            String fingerprint,
            UUID detectionRuleId,
            String detectionRuleType,
            Double detectionObservedValue,
            Double detectionThreshold,
            Integer detectionWindowSeconds,
            Instant detectionRecoveredAt,
            String detectionRecoveryReason,
            String investigationSummary,
            String suspectedCause,
            String mitigationSummary,
            UUID mergedIntoIncidentId,
            String manualIdempotencyKey,
            Instant firstObservedAt,
            Instant createdAt,
            Instant acknowledgedAt,
            UUID acknowledgedBy,
            Instant investigationStartedAt,
            Instant mitigatedAt,
            Instant resolvedAt,
            Instant lastActivityAt,
            int reopenCount,
            UUID createdBy,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId must not be null");
        if (incidentReference == null || incidentReference.isBlank()) {
            throw new InvalidIncidentInputException("incidentReference must not be blank");
        }
        if (title == null || title.isBlank()) {
            throw new InvalidIncidentInputException("Incident title must not be blank");
        }
        this.incidentReference = incidentReference.trim();
        this.title = title.trim();
        this.description = description;
        this.source = Objects.requireNonNull(source, "source must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.severity = Objects.requireNonNull(severity, "severity must not be null");
        this.originalSeverity = Objects.requireNonNull(originalSeverity, "originalSeverity must not be null");
        if (environment == null || environment.isBlank()) {
            throw new InvalidIncidentInputException("environment must not be blank");
        }
        this.environment = environment.trim();
        this.assignedTo = assignedTo;
        this.primaryDetectionCandidateId = primaryDetectionCandidateId;
        this.primaryDetectionEpisodeId = primaryDetectionEpisodeId;
        this.fingerprint = fingerprint;
        this.detectionRuleId = detectionRuleId;
        this.detectionRuleType = detectionRuleType;
        this.detectionObservedValue = detectionObservedValue;
        this.detectionThreshold = detectionThreshold;
        this.detectionWindowSeconds = detectionWindowSeconds;
        this.detectionRecoveredAt = detectionRecoveredAt;
        this.detectionRecoveryReason = detectionRecoveryReason;
        this.investigationSummary = investigationSummary;
        this.suspectedCause = suspectedCause;
        this.mitigationSummary = mitigationSummary;
        this.mergedIntoIncidentId = mergedIntoIncidentId;
        this.manualIdempotencyKey = manualIdempotencyKey;
        this.firstObservedAt = firstObservedAt;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.acknowledgedAt = acknowledgedAt;
        this.acknowledgedBy = acknowledgedBy;
        this.investigationStartedAt = investigationStartedAt;
        this.mitigatedAt = mitigatedAt;
        this.resolvedAt = resolvedAt;
        this.lastActivityAt = lastActivityAt != null ? lastActivityAt : createdAt;
        this.reopenCount = reopenCount;
        this.createdBy = createdBy;
        this.updatedAt = updatedAt != null ? updatedAt : createdAt;
        this.version = version;
    }

    public static Incident createAutomatic(
            IncidentId id,
            UUID projectId,
            UUID serviceId,
            String reference,
            String title,
            String description,
            IncidentSeverity severity,
            String environment,
            UUID detectionCandidateId,
            UUID detectionEpisodeId,
            String fingerprint,
            UUID detectionRuleId,
            String detectionRuleType,
            double observedValue,
            double threshold,
            int windowSeconds,
            Instant firstObservedAt,
            Instant now
    ) {
        return new Incident(
                id,
                projectId,
                serviceId,
                reference,
                IncidentTextSanitizer.sanitizeAndBound(title, 255),
                IncidentTextSanitizer.sanitizeAndBound(description, 10000),
                IncidentSource.AUTOMATIC,
                IncidentStatus.OPEN,
                severity,
                severity,
                environment,
                null,
                Objects.requireNonNull(detectionCandidateId, "detectionCandidateId required for AUTOMATIC incident"),
                Objects.requireNonNull(detectionEpisodeId, "detectionEpisodeId required for AUTOMATIC incident"),
                fingerprint,
                detectionRuleId,
                detectionRuleType,
                observedValue,
                threshold,
                windowSeconds,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                firstObservedAt != null ? firstObservedAt : now,
                now,
                null,
                null,
                null,
                null,
                null,
                now,
                0,
                null,
                now,
                0L
        );
    }

    public static Incident createManual(
            IncidentId id,
            UUID projectId,
            UUID serviceId,
            String reference,
            String title,
            String description,
            IncidentSeverity severity,
            String environment,
            String idempotencyKey,
            Instant firstObservedAt,
            UUID createdBy,
            Instant now,
            int maxTitleLength,
            int maxDescriptionLength
    ) {
        String cleanTitle = IncidentTextSanitizer.sanitizeAndBound(title, maxTitleLength);
        if (cleanTitle == null || cleanTitle.isBlank()) {
            throw new InvalidIncidentInputException("Incident title must not be blank");
        }
        String cleanDesc = IncidentTextSanitizer.sanitizeAndBound(description, maxDescriptionLength);
        return new Incident(
                id,
                projectId,
                serviceId,
                reference,
                cleanTitle,
                cleanDesc,
                IncidentSource.MANUAL,
                IncidentStatus.OPEN,
                severity,
                severity,
                environment,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                idempotencyKey,
                firstObservedAt,
                now,
                null,
                null,
                null,
                null,
                null,
                now,
                0,
                Objects.requireNonNull(createdBy, "createdBy required for MANUAL incident"),
                now,
                0L
        );
    }

    /**
     * Acknowledges an OPEN incident and preserves any existing assignment or assigns
     * to the acknowledging user when currently unassigned (documented policy).
     * Repeated acknowledgment of an already ACKNOWLEDGED incident returns {@code false}.
     */
    public boolean acknowledge(UUID actingUserId, Instant now) {
        Objects.requireNonNull(actingUserId, "actingUserId must not be null");
        if (this.status == IncidentStatus.ACKNOWLEDGED) {
            return false;
        }
        IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.ACKNOWLEDGED);
        this.status = IncidentStatus.ACKNOWLEDGED;
        if (this.acknowledgedAt == null) {
            this.acknowledgedAt = now;
            this.acknowledgedBy = actingUserId;
        }
        if (this.assignedTo == null) {
            this.assignedTo = actingUserId;
        }
        touch(now);
        return true;
    }

    public UUID assign(UUID newAssigneeId, Instant now) {
        Objects.requireNonNull(newAssigneeId, "assigneeUserId must not be null");
        ensureMutableOperational();
        UUID previous = this.assignedTo;
        this.assignedTo = newAssigneeId;
        touch(now);
        return previous;
    }

    public UUID unassign(Instant now) {
        ensureMutableOperational();
        if (this.assignedTo == null) {
            throw new InvalidIncidentAssignmentException("Incident is not currently assigned");
        }
        UUID previous = this.assignedTo;
        this.assignedTo = null;
        touch(now);
        return previous;
    }

    public IncidentStatus startInvestigation(
            UUID actingUserId,
            String investigationSummary,
            String suspectedCause,
            Instant now,
            int maxDescriptionLength
    ) {
        IncidentStatus previous = this.status;
        if (this.status != IncidentStatus.INVESTIGATING) {
            IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.INVESTIGATING);
            this.status = IncidentStatus.INVESTIGATING;
        }
        if (this.investigationStartedAt == null) {
            this.investigationStartedAt = now;
        }
        if (this.assignedTo == null && actingUserId != null) {
            this.assignedTo = actingUserId;
        }
        if (investigationSummary != null && !investigationSummary.isBlank()) {
            this.investigationSummary = IncidentTextSanitizer.sanitizeAndBound(investigationSummary, maxDescriptionLength);
        }
        if (suspectedCause != null && !suspectedCause.isBlank()) {
            this.suspectedCause = IncidentTextSanitizer.sanitizeAndBound(suspectedCause, maxDescriptionLength);
        }
        touch(now);
        return previous;
    }

    public void updateDetails(
            String newTitle,
            String newDescription,
            String newInvestigationSummary,
            String newSuspectedCause,
            Instant now,
            int maxTitleLength,
            int maxDescriptionLength
    ) {
        if (this.status == IncidentStatus.MERGED) {
            throw new InvalidIncidentTransitionException("Merged incidents cannot be modified");
        }
        if (newTitle != null) {
            String cleanTitle = IncidentTextSanitizer.sanitizeAndBound(newTitle, maxTitleLength);
            if (cleanTitle.isBlank()) {
                throw new InvalidIncidentInputException("Incident title must not be blank");
            }
            this.title = cleanTitle;
        }
        if (newDescription != null) {
            this.description = IncidentTextSanitizer.sanitizeAndBound(newDescription, maxDescriptionLength);
        }
        if (newInvestigationSummary != null) {
            this.investigationSummary = IncidentTextSanitizer.sanitizeAndBound(newInvestigationSummary, maxDescriptionLength);
        }
        if (newSuspectedCause != null) {
            this.suspectedCause = IncidentTextSanitizer.sanitizeAndBound(newSuspectedCause, maxDescriptionLength);
        }
        touch(now);
    }

    public IncidentSeverity changeSeverity(IncidentSeverity targetSeverity, String reason, Instant now) {
        Objects.requireNonNull(targetSeverity, "targetSeverity must not be null");
        ensureMutableOperational();
        if (reason == null || reason.isBlank()) {
            throw new InvalidIncidentInputException("Severity change reason is required");
        }
        IncidentSeverity previous = this.severity;
        this.severity = targetSeverity;
        touch(now);
        return previous;
    }

    public IncidentStatus mitigate(String summary, Instant now, int maxDescriptionLength) {
        if (summary == null || summary.isBlank()) {
            throw new InvalidIncidentInputException("Mitigation summary must not be blank");
        }
        IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.MITIGATED);
        IncidentStatus previous = this.status;
        this.status = IncidentStatus.MITIGATED;
        this.mitigatedAt = now;
        this.mitigationSummary = IncidentTextSanitizer.sanitizeAndBound(summary, maxDescriptionLength);
        touch(now);
        return previous;
    }

    public IncidentStatus resolve(String resolutionSummary, Instant now) {
        if (resolutionSummary == null || resolutionSummary.isBlank()) {
            throw new InvalidResolutionException("Resolution summary must not be blank");
        }
        if (this.status == IncidentStatus.RESOLVED) {
            throw new IncidentAlreadyResolvedException("Incident is already resolved");
        }
        IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.RESOLVED);
        IncidentStatus previous = this.status;
        this.status = IncidentStatus.RESOLVED;
        this.resolvedAt = now;
        touch(now);
        return previous;
    }

    public IncidentStatus reopen(String reason, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidIncidentReopenException("Reopening reason is required");
        }
        if (this.status != IncidentStatus.RESOLVED) {
            throw new InvalidIncidentReopenException("Only RESOLVED incidents can be reopened");
        }
        IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.OPEN);
        IncidentStatus previous = this.status;
        this.status = IncidentStatus.OPEN;
        this.reopenCount += 1;
        touch(now);
        return previous;
    }

    public IncidentStatus markMerged(UUID targetIncidentId, Instant now) {
        Objects.requireNonNull(targetIncidentId, "targetIncidentId must not be null");
        if (targetIncidentId.equals(this.id.value())) {
            throw new InvalidIncidentMergeException("Cannot merge an incident into itself");
        }
        if (this.status == IncidentStatus.MERGED) {
            throw new InvalidIncidentMergeException("Source incident is already merged");
        }
        IncidentTransitionPolicy.validateTransition(this.status, IncidentStatus.MERGED);
        IncidentStatus previous = this.status;
        this.status = IncidentStatus.MERGED;
        this.mergedIntoIncidentId = targetIncidentId;
        touch(now);
        return previous;
    }

    public boolean recordDetectionRecovery(Instant recoveredAt, String reason) {
        if (this.detectionRecoveredAt != null) {
            return false;
        }
        this.detectionRecoveredAt = recoveredAt;
        this.detectionRecoveryReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        // Intentionally does NOT close or resolve the incident
        return true;
    }

    private void ensureMutableOperational() {
        if (this.status == IncidentStatus.RESOLVED) {
            throw new IncidentAlreadyResolvedException("Resolved incident must be reopened before operational updates");
        }
        if (this.status == IncidentStatus.MERGED) {
            throw new InvalidIncidentTransitionException("Merged incidents cannot be modified");
        }
    }

    private void touch(Instant now) {
        this.lastActivityAt = now;
        this.updatedAt = now;
    }

    public IncidentId getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getServiceId() { return serviceId; }
    public String getIncidentReference() { return incidentReference; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public IncidentSource getSource() { return source; }
    public IncidentStatus getStatus() { return status; }
    public IncidentSeverity getSeverity() { return severity; }
    public IncidentSeverity getOriginalSeverity() { return originalSeverity; }
    public String getEnvironment() { return environment; }
    public UUID getAssignedTo() { return assignedTo; }
    public UUID getPrimaryDetectionCandidateId() { return primaryDetectionCandidateId; }
    public UUID getPrimaryDetectionEpisodeId() { return primaryDetectionEpisodeId; }
    public String getFingerprint() { return fingerprint; }
    public UUID getDetectionRuleId() { return detectionRuleId; }
    public String getDetectionRuleType() { return detectionRuleType; }
    public Double getDetectionObservedValue() { return detectionObservedValue; }
    public Double getDetectionThreshold() { return detectionThreshold; }
    public Integer getDetectionWindowSeconds() { return detectionWindowSeconds; }
    public Instant getDetectionRecoveredAt() { return detectionRecoveredAt; }
    public String getDetectionRecoveryReason() { return detectionRecoveryReason; }
    public String getInvestigationSummary() { return investigationSummary; }
    public String getSuspectedCause() { return suspectedCause; }
    public String getMitigationSummary() { return mitigationSummary; }
    public UUID getMergedIntoIncidentId() { return mergedIntoIncidentId; }
    public String getManualIdempotencyKey() { return manualIdempotencyKey; }
    public Instant getFirstObservedAt() { return firstObservedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public UUID getAcknowledgedBy() { return acknowledgedBy; }
    public Instant getInvestigationStartedAt() { return investigationStartedAt; }
    public Instant getMitigatedAt() { return mitigatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public Instant getLastActivityAt() { return lastActivityAt; }
    public int getReopenCount() { return reopenCount; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
