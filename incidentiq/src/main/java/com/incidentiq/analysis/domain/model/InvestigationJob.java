package com.incidentiq.analysis.domain.model;

import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import com.incidentiq.analysis.domain.exception.InvalidInvestigationTransitionException;
import com.incidentiq.analysis.domain.policy.InvestigationTransitionPolicy;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Rich domain aggregate governing the durable lifecycle of an AI incident investigation job.
 * Pure Java — free of Spring, Spring AI, JPA, and Kafka dependencies.
 */
public final class InvestigationJob {

    private final UUID id;
    private final UUID projectId;
    private final UUID incidentId;
    private final UUID serviceId;
    private final String environment;
    private final InvestigationTrigger triggerType;
    private final UUID triggerEventId;
    private final String idempotencyKey;
    private final String contextRevision;
    private final InvestigationType investigationType;
    private final boolean includeTimeline;
    private final boolean includeRelatedTraceLogs;
    private final String requestReason;
    private final UUID requestedBy;
    private InvestigationStatus status;
    private final LlmProvider provider;
    private final String modelName;
    private final String promptVersion;
    private int attemptCount;
    private final int maxAttempts;
    private Instant nextAttemptAt;
    private String claimedBy;
    private UUID claimToken;
    private Instant claimedUntil;
    private final String correlationId;
    private final Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private Instant failedAt;
    private Instant cancelledAt;
    private String failureCode;
    private String sanitizedErrorSummary;
    private final long version;

    public InvestigationJob(
            UUID id,
            UUID projectId,
            UUID incidentId,
            UUID serviceId,
            String environment,
            InvestigationTrigger triggerType,
            UUID triggerEventId,
            String idempotencyKey,
            String contextRevision,
            InvestigationType investigationType,
            boolean includeTimeline,
            boolean includeRelatedTraceLogs,
            String requestReason,
            UUID requestedBy,
            InvestigationStatus status,
            LlmProvider provider,
            String modelName,
            String promptVersion,
            int attemptCount,
            int maxAttempts,
            Instant nextAttemptAt,
            String claimedBy,
            UUID claimToken,
            Instant claimedUntil,
            String correlationId,
            Instant createdAt,
            Instant startedAt,
            Instant completedAt,
            Instant failedAt,
            Instant cancelledAt,
            String failureCode,
            String sanitizedErrorSummary,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "job id must not be null");
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.incidentId = Objects.requireNonNull(incidentId, "incidentId must not be null");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId must not be null");
        if (environment == null || environment.isBlank()) {
            throw new InvalidAnalysisInputException("environment must not be blank");
        }
        this.environment = environment.trim();
        this.triggerType = Objects.requireNonNull(triggerType, "triggerType must not be null");
        this.triggerEventId = triggerEventId;
        this.idempotencyKey = idempotencyKey;
        if (contextRevision == null || contextRevision.isBlank()) {
            throw new InvalidAnalysisInputException("contextRevision must not be blank");
        }
        this.contextRevision = contextRevision.trim();
        this.investigationType = Objects.requireNonNull(investigationType, "investigationType must not be null");
        this.includeTimeline = includeTimeline;
        this.includeRelatedTraceLogs = includeRelatedTraceLogs;
        this.requestReason = requestReason;
        this.requestedBy = requestedBy;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        if (modelName == null || modelName.isBlank()) {
            throw new InvalidAnalysisInputException("modelName must not be blank");
        }
        this.modelName = modelName.trim();
        if (promptVersion == null || promptVersion.isBlank()) {
            throw new InvalidAnalysisInputException("promptVersion must not be blank");
        }
        this.promptVersion = promptVersion.trim();
        if (attemptCount < 0 || maxAttempts < 1) {
            throw new InvalidAnalysisInputException("Invalid attempt bounds");
        }
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        this.claimedBy = claimedBy;
        this.claimToken = claimToken;
        this.claimedUntil = claimedUntil;
        this.correlationId = correlationId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.failedAt = failedAt;
        this.cancelledAt = cancelledAt;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = sanitizedErrorSummary;
        this.version = version;
    }

    public static InvestigationJob createAutomatic(
            UUID id,
            UUID projectId,
            UUID incidentId,
            UUID serviceId,
            String environment,
            UUID triggerEventId,
            String contextRevision,
            LlmProvider provider,
            String modelName,
            String promptVersion,
            int maxAttempts,
            String correlationId,
            Instant now
    ) {
        return new InvestigationJob(
                id,
                projectId,
                incidentId,
                serviceId,
                environment,
                InvestigationTrigger.AUTOMATIC,
                Objects.requireNonNull(triggerEventId, "triggerEventId required for AUTOMATIC job"),
                null,
                contextRevision,
                InvestigationType.ROOT_CAUSE_ANALYSIS,
                true,
                true,
                "Automatic investigation triggered on incident creation",
                null,
                InvestigationStatus.QUEUED,
                provider,
                modelName,
                promptVersion,
                0,
                maxAttempts,
                now,
                null,
                null,
                null,
                correlationId,
                now,
                null,
                null,
                null,
                null,
                null,
                null,
                0L
        );
    }

    public static InvestigationJob createManual(
            UUID id,
            UUID projectId,
            UUID incidentId,
            UUID serviceId,
            String environment,
            String idempotencyKey,
            String contextRevision,
            InvestigationType investigationType,
            boolean includeTimeline,
            boolean includeRelatedTraceLogs,
            String reason,
            UUID requestedBy,
            LlmProvider provider,
            String modelName,
            String promptVersion,
            int maxAttempts,
            String correlationId,
            Instant now
    ) {
        return new InvestigationJob(
                id,
                projectId,
                incidentId,
                serviceId,
                environment,
                InvestigationTrigger.MANUAL,
                null,
                idempotencyKey,
                contextRevision,
                investigationType,
                includeTimeline,
                includeRelatedTraceLogs,
                reason,
                Objects.requireNonNull(requestedBy, "requestedBy required for MANUAL job"),
                InvestigationStatus.QUEUED,
                provider,
                modelName,
                promptVersion,
                0,
                maxAttempts,
                now,
                null,
                null,
                null,
                correlationId,
                now,
                null,
                null,
                null,
                null,
                null,
                null,
                0L
        );
    }

    public void claim(String workerId, UUID token, Instant leaseUntil, Instant now) {
        if (workerId == null || workerId.isBlank()) {
            throw new InvalidAnalysisInputException("workerId must not be blank");
        }
        Objects.requireNonNull(token, "claimToken must not be null");
        Objects.requireNonNull(leaseUntil, "leaseUntil must not be null");
        InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.RUNNING);
        this.status = InvestigationStatus.RUNNING;
        this.attemptCount += 1;
        this.claimedBy = workerId;
        this.claimToken = token;
        this.claimedUntil = leaseUntil;
        if (this.startedAt == null) {
            this.startedAt = now;
        }
    }

    public void markCompleted(UUID expectedToken, Instant now) {
        verifyLease(expectedToken);
        InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.COMPLETED);
        this.status = InvestigationStatus.COMPLETED;
        this.completedAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
        this.failureCode = null;
        this.sanitizedErrorSummary = null;
    }

    public void scheduleRetry(UUID expectedToken, String failureCode, String sanitizedError, Instant nextAttemptAt) {
        verifyLease(expectedToken);
        if (this.attemptCount >= this.maxAttempts) {
            throw new InvalidInvestigationTransitionException("Max attempts exhausted; cannot schedule retry");
        }
        InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.RETRY_SCHEDULED);
        this.status = InvestigationStatus.RETRY_SCHEDULED;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = sanitizedError;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void markFailed(UUID expectedToken, String failureCode, String sanitizedError, Instant now) {
        verifyLease(expectedToken);
        InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.FAILED);
        this.status = InvestigationStatus.FAILED;
        this.failureCode = failureCode;
        this.sanitizedErrorSummary = sanitizedError;
        this.failedAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void cancel(Instant now, String reason) {
        if (this.status == InvestigationStatus.CANCELLED) {
            return;
        }
        InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.CANCELLED);
        this.status = InvestigationStatus.CANCELLED;
        this.cancelledAt = now;
        this.failureCode = "CANCELLED_BY_USER";
        this.sanitizedErrorSummary = reason != null ? reason : "Cancelled by authorized user";
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    public void recoverExpiredLease(Instant now, Instant nextAttemptAt) {
        if (this.status != InvestigationStatus.RUNNING) {
            throw new InvalidInvestigationTransitionException("Only RUNNING jobs can recover expired leases");
        }
        if (this.attemptCount >= this.maxAttempts) {
            InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.FAILED);
            this.status = InvestigationStatus.FAILED;
            this.failedAt = now;
            this.failureCode = "LEASE_EXPIRED_MAX_ATTEMPTS";
            this.sanitizedErrorSummary = "Worker lease expired after reaching maximum retry attempts";
        } else {
            InvestigationTransitionPolicy.validateTransition(this.status, InvestigationStatus.RETRY_SCHEDULED);
            this.status = InvestigationStatus.RETRY_SCHEDULED;
            this.nextAttemptAt = nextAttemptAt;
            this.failureCode = "LEASE_EXPIRED";
            this.sanitizedErrorSummary = "Worker lease expired; rescheduled for recovery";
        }
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
    }

    private void verifyLease(UUID expectedToken) {
        if (this.claimToken == null || !this.claimToken.equals(expectedToken)) {
            throw new InvalidInvestigationTransitionException("Stale or missing job claim token");
        }
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getIncidentId() { return incidentId; }
    public UUID getServiceId() { return serviceId; }
    public String getEnvironment() { return environment; }
    public InvestigationTrigger getTriggerType() { return triggerType; }
    public UUID getTriggerEventId() { return triggerEventId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getContextRevision() { return contextRevision; }
    public InvestigationType getInvestigationType() { return investigationType; }
    public boolean isIncludeTimeline() { return includeTimeline; }
    public boolean isIncludeRelatedTraceLogs() { return includeRelatedTraceLogs; }
    public String getRequestReason() { return requestReason; }
    public UUID getRequestedBy() { return requestedBy; }
    public InvestigationStatus getStatus() { return status; }
    public LlmProvider getProvider() { return provider; }
    public String getModelName() { return modelName; }
    public String getPromptVersion() { return promptVersion; }
    public int getAttemptCount() { return attemptCount; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getClaimedBy() { return claimedBy; }
    public UUID getClaimToken() { return claimToken; }
    public Instant getClaimedUntil() { return claimedUntil; }
    public String getCorrelationId() { return correlationId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Instant getFailedAt() { return failedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getFailureCode() { return failureCode; }
    public String getSanitizedErrorSummary() { return sanitizedErrorSummary; }
    public long getVersion() { return version; }
}
