package com.incidentiq.analysis.application.port.out;

import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationAttempt;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import com.incidentiq.analysis.domain.model.TokenUsage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface InvestigationRepositoryPort {

    InvestigationJob insertJobIgnoringConflict(InvestigationJob job);

    Optional<InvestigationJob> findJobById(UUID projectId, UUID jobId);

    Optional<InvestigationJob> findJobByManualIdempotencyKey(UUID projectId, UUID incidentId, String idempotencyKey);

    Optional<InvestigationJob> findJobByAutoTrigger(UUID incidentId, UUID triggerEventId, String contextRevision);

    List<InvestigationJob> findJobsByIncident(UUID projectId, UUID incidentId, int page, int size);

    List<InvestigationJob> claimPendingBatch(String workerId, UUID claimToken, Instant now, Instant leaseUntil, int limit);

    Optional<InvestigationJob> claimSpecificJob(UUID jobId, String workerId, UUID claimToken, Instant now, Instant leaseUntil);

    int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int batchSize);

    boolean updateJobWithLeaseCheck(InvestigationJob job, UUID expectedClaimToken, long expectedVersion);

    boolean updateJobWithExpectedVersion(InvestigationJob job, long expectedVersion);

    long countJobsCreatedSince(UUID projectId, Instant since);

    long countQueuedOrRunningJobs();

    InvestigationAttempt insertAttempt(InvestigationAttempt attempt);

    void updateAttempt(InvestigationAttempt attempt);

    InvestigationResult insertAnalysisIgnoringConflict(InvestigationResult result);

    Optional<InvestigationResult> findAnalysisById(UUID projectId, UUID incidentId, UUID analysisId);

    Optional<InvestigationResult> findAnalysisByJobId(UUID projectId, UUID jobId);

    List<InvestigationResult> findAnalysesByIncident(UUID projectId, UUID incidentId, int page, int size);

    long countAnalysesByIncident(UUID projectId, UUID incidentId);

    void insertEvidenceBatch(List<EvidenceReference> evidence);

    List<EvidenceReference> findEvidenceByJobId(UUID jobId);

    void insertUsage(TokenUsage usage);

    ProjectUsageSummary aggregateUsage(UUID projectId, Instant from, Instant to);

    long sumMonthlyTokens(UUID projectId, Instant monthStart);

    AnalysisFeedback insertFeedback(AnalysisFeedback feedback);

    List<AnalysisFeedback> findFeedbackByAnalysisId(UUID projectId, UUID analysisId);

    Optional<ProjectAiSettings> findProjectAiSettings(UUID projectId);

    ProjectAiSettings upsertProjectAiSettings(ProjectAiSettings settings);

    record ProjectUsageSummary(
            long totalJobs,
            long completedJobs,
            long failedJobs,
            long totalAttempts,
            long totalInputTokens,
            long totalOutputTokens,
            long totalTokens,
            java.math.BigDecimal totalEstimatedCostUsd,
            Map<String, Long> tokensByProvider
    ) {
    }
}
