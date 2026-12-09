package com.incidentiq.analysis.infrastructure.persistence.adapter;

import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.AnalysisStatus;
import com.incidentiq.analysis.domain.model.AttemptStatus;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.FeedbackType;
import com.incidentiq.analysis.domain.model.InvestigationAttempt;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationObservation;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationStatus;
import com.incidentiq.analysis.domain.model.InvestigationTrigger;
import com.incidentiq.analysis.domain.model.InvestigationType;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import com.incidentiq.analysis.domain.model.RemediationRecommendation;
import com.incidentiq.analysis.domain.model.RootCauseHypothesis;
import com.incidentiq.analysis.domain.model.TokenUsage;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class JdbcInvestigationRepositoryAdapter implements InvestigationRepositoryPort {

    private static final String JOB_COLUMNS = """
            id, project_id, incident_id, service_id, environment, trigger_type, trigger_event_id,
            idempotency_key, context_revision, investigation_type, include_timeline,
            include_related_trace_logs, request_reason, requested_by, status, provider, model_name,
            prompt_version, attempt_count, max_attempts, next_attempt_at, claimed_by, claim_token,
            claimed_until, correlation_id, created_at, started_at, completed_at, failed_at,
            cancelled_at, failure_code, sanitized_error_summary, version
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;
    private final ObjectMapper objectMapper;

    public JdbcInvestigationRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbcTemplate,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbcTemplate = namedJdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public InvestigationJob insertJobIgnoringConflict(InvestigationJob j) {
        String conflictClause = j.getTriggerEventId() != null
                ? "ON CONFLICT (incident_id, trigger_event_id, context_revision) WHERE trigger_event_id IS NOT NULL DO NOTHING"
                : (j.getIdempotencyKey() != null
                ? "ON CONFLICT (project_id, incident_id, idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING"
                : "");
        String sql = """
                INSERT INTO investigation_jobs (
                    id, project_id, incident_id, service_id, environment, trigger_type, trigger_event_id,
                    idempotency_key, context_revision, investigation_type, include_timeline,
                    include_related_trace_logs, request_reason, requested_by, status, provider, model_name,
                    prompt_version, attempt_count, max_attempts, next_attempt_at, claimed_by, claim_token,
                    claimed_until, correlation_id, created_at, started_at, completed_at, failed_at,
                    cancelled_at, failure_code, sanitized_error_summary, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?
                )
                """ + conflictClause + "\nRETURNING " + JOB_COLUMNS;

        List<InvestigationJob> rows = jdbcTemplate.query(
                sql,
                this::mapJob,
                j.getId(), j.getProjectId(), j.getIncidentId(), j.getServiceId(), j.getEnvironment(),
                j.getTriggerType().name(), j.getTriggerEventId(), j.getIdempotencyKey(), j.getContextRevision(),
                j.getInvestigationType().name(), j.isIncludeTimeline(), j.isIncludeRelatedTraceLogs(),
                j.getRequestReason(), j.getRequestedBy(), j.getStatus().name(), j.getProvider().name(),
                j.getModelName(), j.getPromptVersion(), j.getAttemptCount(), j.getMaxAttempts(),
                toUtc(j.getNextAttemptAt()), j.getClaimedBy(), j.getClaimToken(), toUtc(j.getClaimedUntil()),
                j.getCorrelationId(), toUtc(j.getCreatedAt()), toUtc(j.getStartedAt()), toUtc(j.getCompletedAt()),
                toUtc(j.getFailedAt()), toUtc(j.getCancelledAt()), j.getFailureCode(),
                j.getSanitizedErrorSummary(), j.getVersion()
        );
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public Optional<InvestigationJob> findJobById(UUID projectId, UUID jobId) {
        return jdbcTemplate.query(
                "SELECT " + JOB_COLUMNS + " FROM investigation_jobs WHERE id = ? AND project_id = ?",
                this::mapJob, jobId, projectId
        ).stream().findFirst();
    }

    @Override
    public Optional<InvestigationJob> findJobByManualIdempotencyKey(UUID projectId, UUID incidentId, String idempotencyKey) {
        return jdbcTemplate.query(
                "SELECT " + JOB_COLUMNS + " FROM investigation_jobs WHERE project_id = ? AND incident_id = ? AND idempotency_key = ?",
                this::mapJob, projectId, incidentId, idempotencyKey
        ).stream().findFirst();
    }

    @Override
    public Optional<InvestigationJob> findJobByAutoTrigger(UUID incidentId, UUID triggerEventId, String contextRevision) {
        return jdbcTemplate.query(
                "SELECT " + JOB_COLUMNS + " FROM investigation_jobs WHERE incident_id = ? AND trigger_event_id = ? AND context_revision = ?",
                this::mapJob, incidentId, triggerEventId, contextRevision
        ).stream().findFirst();
    }

    @Override
    public List<InvestigationJob> findJobsByIncident(UUID projectId, UUID incidentId, int page, int size) {
        return jdbcTemplate.query(
                "SELECT " + JOB_COLUMNS + " FROM investigation_jobs WHERE project_id = ? AND incident_id = ? ORDER BY created_at DESC LIMIT ? OFFSET ?",
                this::mapJob, projectId, incidentId, size, (long) page * size
        );
    }

    @Override
    public List<InvestigationJob> claimPendingBatch(
            String workerId, UUID claimToken, Instant now, Instant leaseUntil, int limit
    ) {
        String sql = """
                WITH next_jobs AS (
                    SELECT id
                    FROM investigation_jobs
                    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED')
                      AND next_attempt_at <= ?
                    ORDER BY created_at ASC
                    FOR UPDATE SKIP LOCKED
                    LIMIT ?
                )
                UPDATE investigation_jobs j
                SET status = 'RUNNING',
                    attempt_count = j.attempt_count + 1,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    started_at = COALESCE(j.started_at, ?),
                    version = j.version + 1
                FROM next_jobs
                WHERE j.id = next_jobs.id
                RETURNING\s""" + qualifiedJobColumns("j");

        return jdbcTemplate.query(
                sql, this::mapJob,
                toUtc(now), limit, workerId, claimToken, toUtc(leaseUntil), toUtc(now)
        );
    }

    @Override
    public Optional<InvestigationJob> claimSpecificJob(
            UUID jobId, String workerId, UUID claimToken, Instant now, Instant leaseUntil
    ) {
        String sql = """
                UPDATE investigation_jobs j
                SET status = 'RUNNING',
                    attempt_count = j.attempt_count + 1,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    started_at = COALESCE(j.started_at, ?),
                    version = j.version + 1
                WHERE j.id = ?
                  AND j.status IN ('QUEUED', 'RETRY_SCHEDULED')
                  AND j.next_attempt_at <= ?
                RETURNING\s""" + qualifiedJobColumns("j");

        return jdbcTemplate.query(
                sql, this::mapJob,
                workerId, claimToken, toUtc(leaseUntil), toUtc(now), jobId, toUtc(now)
        ).stream().findFirst();
    }

    @Override
    public int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int batchSize) {
        String sql = """
                WITH expired AS (
                    SELECT id
                    FROM investigation_jobs
                    WHERE status = 'RUNNING'
                      AND claimed_until < ?
                    ORDER BY claimed_until ASC
                    FOR UPDATE SKIP LOCKED
                    LIMIT ?
                )
                UPDATE investigation_jobs j
                SET status = CASE WHEN j.attempt_count >= j.max_attempts THEN 'FAILED' ELSE 'RETRY_SCHEDULED' END,
                    next_attempt_at = ?,
                    failed_at = CASE WHEN j.attempt_count >= j.max_attempts THEN ? ELSE j.failed_at END,
                    failure_code = CASE
                        WHEN j.attempt_count >= j.max_attempts THEN 'LEASE_EXPIRED_MAX_ATTEMPTS'
                        ELSE 'LEASE_EXPIRED'
                    END,
                    sanitized_error_summary = CASE
                        WHEN j.attempt_count >= j.max_attempts THEN 'Worker lease expired after max attempts'
                        ELSE 'Worker lease expired; rescheduled for recovery'
                    END,
                    claimed_by = NULL,
                    claim_token = NULL,
                    claimed_until = NULL,
                    version = j.version + 1
                FROM expired
                WHERE j.id = expired.id
                """;
        return jdbcTemplate.update(sql, toUtc(now), batchSize, toUtc(nextAttemptAt), toUtc(now));
    }

    @Override
    public boolean updateJobWithLeaseCheck(InvestigationJob j, UUID expectedClaimToken, long expectedVersion) {
        int rows = jdbcTemplate.update(
                """
                UPDATE investigation_jobs
                SET status = ?,
                    next_attempt_at = ?,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    completed_at = ?,
                    failed_at = ?,
                    cancelled_at = ?,
                    failure_code = ?,
                    sanitized_error_summary = ?,
                    version = version + 1
                WHERE id = ?
                  AND project_id = ?
                  AND claim_token = ?
                  AND version = ?
                """,
                j.getStatus().name(), toUtc(j.getNextAttemptAt()), j.getClaimedBy(), j.getClaimToken(),
                toUtc(j.getClaimedUntil()), toUtc(j.getCompletedAt()), toUtc(j.getFailedAt()),
                toUtc(j.getCancelledAt()), j.getFailureCode(), j.getSanitizedErrorSummary(),
                j.getId(), j.getProjectId(), expectedClaimToken, expectedVersion
        );
        return rows > 0;
    }

    @Override
    public boolean updateJobWithExpectedVersion(InvestigationJob j, long expectedVersion) {
        int rows = jdbcTemplate.update(
                """
                UPDATE investigation_jobs
                SET status = ?,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    cancelled_at = ?,
                    failure_code = ?,
                    sanitized_error_summary = ?,
                    version = version + 1
                WHERE id = ?
                  AND project_id = ?
                  AND version = ?
                """,
                j.getStatus().name(), j.getClaimedBy(), j.getClaimToken(), toUtc(j.getClaimedUntil()),
                toUtc(j.getCancelledAt()), j.getFailureCode(), j.getSanitizedErrorSummary(),
                j.getId(), j.getProjectId(), expectedVersion
        );
        return rows > 0;
    }

    @Override
    public long countJobsCreatedSince(UUID projectId, Instant since) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM investigation_jobs WHERE project_id = ? AND created_at >= ?",
                Long.class, projectId, toUtc(since)
        );
        return cnt != null ? cnt : 0L;
    }

    @Override
    public long countQueuedOrRunningJobs() {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM investigation_jobs WHERE status IN ('QUEUED', 'RUNNING', 'RETRY_SCHEDULED')",
                Long.class
        );
        return cnt != null ? cnt : 0L;
    }

    @Override
    public InvestigationAttempt insertAttempt(InvestigationAttempt a) {
        jdbcTemplate.update(
                """
                INSERT INTO investigation_attempts (
                    id, job_id, attempt_number, provider, model_name, status, started_at,
                    completed_at, duration_ms, provider_request_id, tool_calls_count,
                    failure_code, sanitized_error_summary
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                a.id(), a.jobId(), a.attemptNumber(), a.provider().name(), a.modelName(),
                a.status().name(), toUtc(a.startedAt()), toUtc(a.completedAt()), a.durationMs(),
                a.providerRequestId(), a.toolCallsCount(), a.failureCode(), a.sanitizedErrorSummary()
        );
        return a;
    }

    @Override
    public void updateAttempt(InvestigationAttempt a) {
        jdbcTemplate.update(
                """
                UPDATE investigation_attempts
                SET status = ?,
                    completed_at = ?,
                    duration_ms = ?,
                    provider_request_id = ?,
                    tool_calls_count = ?,
                    failure_code = ?,
                    sanitized_error_summary = ?
                WHERE id = ?
                """,
                a.status().name(), toUtc(a.completedAt()), a.durationMs(), a.providerRequestId(),
                a.toolCallsCount(), a.failureCode(), a.sanitizedErrorSummary(), a.id()
        );
    }

    @Override
    public InvestigationResult insertAnalysisIgnoringConflict(InvestigationResult r) {
        String structuredJson = serializeStructuredPayload(r);
        List<InvestigationResult> inserted = jdbcTemplate.query(
                """
                INSERT INTO incident_analyses (
                    id, job_id, project_id, incident_id, summary, analysis_status, provider,
                    model_name, prompt_version, context_hash, context_truncated, structured_result, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)
                ON CONFLICT (job_id) DO NOTHING
                RETURNING id, job_id, project_id, incident_id, summary, analysis_status, provider,
                          model_name, prompt_version, context_hash, context_truncated,
                          structured_result::text AS result_json, created_at
                """,
                this::mapAnalysis,
                r.id(), r.jobId(), r.projectId(), r.incidentId(), r.summary(), r.analysisStatus().name(),
                r.provider().name(), r.modelName(), r.promptVersion(), r.contextHash(),
                r.contextTruncated(), structuredJson, toUtc(r.createdAt())
        );
        if (!inserted.isEmpty()) {
            return inserted.getFirst();
        }
        return findAnalysisByJobId(r.projectId(), r.jobId()).orElse(r);
    }

    @Override
    public Optional<InvestigationResult> findAnalysisById(UUID projectId, UUID incidentId, UUID analysisId) {
        return jdbcTemplate.query(
                """
                SELECT id, job_id, project_id, incident_id, summary, analysis_status, provider,
                       model_name, prompt_version, context_hash, context_truncated,
                       structured_result::text AS result_json, created_at
                FROM incident_analyses
                WHERE id = ? AND project_id = ? AND incident_id = ?
                """,
                this::mapAnalysis, analysisId, projectId, incidentId
        ).stream().findFirst();
    }

    @Override
    public Optional<InvestigationResult> findAnalysisByJobId(UUID projectId, UUID jobId) {
        return jdbcTemplate.query(
                """
                SELECT id, job_id, project_id, incident_id, summary, analysis_status, provider,
                       model_name, prompt_version, context_hash, context_truncated,
                       structured_result::text AS result_json, created_at
                FROM incident_analyses
                WHERE job_id = ? AND project_id = ?
                """,
                this::mapAnalysis, jobId, projectId
        ).stream().findFirst();
    }

    @Override
    public List<InvestigationResult> findAnalysesByIncident(UUID projectId, UUID incidentId, int page, int size) {
        return jdbcTemplate.query(
                """
                SELECT id, job_id, project_id, incident_id, summary, analysis_status, provider,
                       model_name, prompt_version, context_hash, context_truncated,
                       structured_result::text AS result_json, created_at
                FROM incident_analyses
                WHERE project_id = ? AND incident_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT ? OFFSET ?
                """,
                this::mapAnalysis, projectId, incidentId, size, (long) page * size
        );
    }

    @Override
    public long countAnalysesByIncident(UUID projectId, UUID incidentId) {
        Long cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM incident_analyses WHERE project_id = ? AND incident_id = ?",
                Long.class, projectId, incidentId
        );
        return cnt != null ? cnt : 0L;
    }

    @Override
    public void insertEvidenceBatch(List<EvidenceReference> evidence) {
        if (evidence == null || evidence.isEmpty()) {
            return;
        }
        for (EvidenceReference e : evidence) {
            jdbcTemplate.update(
                    """
                    INSERT INTO analysis_evidence (
                        id, job_id, evidence_identifier, evidence_type, source_resource_id,
                        sanitized_summary, source_timestamp, created_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (job_id, evidence_identifier) DO NOTHING
                    """,
                    e.id(), e.jobId(), e.evidenceIdentifier(), e.evidenceType(), e.sourceResourceId(),
                    e.sanitizedSummary(), toUtc(e.sourceTimestamp()), toUtc(e.createdAt())
            );
        }
    }

    @Override
    public List<EvidenceReference> findEvidenceByJobId(UUID jobId) {
        return jdbcTemplate.query(
                """
                SELECT id, job_id, evidence_identifier, evidence_type, source_resource_id,
                       sanitized_summary, source_timestamp, created_at
                FROM analysis_evidence
                WHERE job_id = ?
                ORDER BY LENGTH(evidence_identifier), evidence_identifier ASC
                """,
                (rs, rowNum) -> new EvidenceReference(
                        rs.getObject("id", UUID.class),
                        rs.getObject("job_id", UUID.class),
                        rs.getString("evidence_identifier"),
                        rs.getString("evidence_type"),
                        rs.getString("source_resource_id"),
                        rs.getString("sanitized_summary"),
                        toInstant(rs, "source_timestamp"),
                        toInstant(rs, "created_at")
                ),
                jobId
        );
    }

    @Override
    public void insertUsage(TokenUsage u) {
        jdbcTemplate.update(
                """
                INSERT INTO analysis_usage (
                    id, attempt_id, job_id, project_id, provider, model_name,
                    input_tokens, output_tokens, total_tokens, estimated_cost,
                    currency, pricing_version, usage_source, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                u.id(), u.attemptId(), u.jobId(), u.projectId(), u.provider().name(), u.modelName(),
                u.inputTokens(), u.outputTokens(), u.totalTokens(), u.estimatedCost(),
                u.currency(), u.pricingVersion(), u.usageSource().name(), toUtc(u.createdAt())
        );
    }

    @Override
    public ProjectUsageSummary aggregateUsage(UUID projectId, Instant from, Instant to) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("fromTs", toUtc(from))
                .addValue("toTs", toUtc(to));

        Map<String, Object> jobAgg = namedJdbcTemplate.queryForMap(
                """
                SELECT
                    COUNT(*) AS total_jobs,
                    COUNT(*) FILTER (WHERE status = 'COMPLETED') AS completed_jobs,
                    COUNT(*) FILTER (WHERE status = 'FAILED') AS failed_jobs
                FROM investigation_jobs
                WHERE project_id = :projectId
                  AND created_at >= :fromTs
                  AND created_at <= :toTs
                """,
                params
        );

        Map<String, Object> usageAgg = namedJdbcTemplate.queryForMap(
                """
                SELECT
                    COUNT(*) AS total_attempts,
                    COALESCE(SUM(input_tokens), 0) AS input_tokens,
                    COALESCE(SUM(output_tokens), 0) AS output_tokens,
                    COALESCE(SUM(total_tokens), 0) AS total_tokens,
                    COALESCE(SUM(estimated_cost), 0) AS total_cost
                FROM analysis_usage
                WHERE project_id = :projectId
                  AND created_at >= :fromTs
                  AND created_at <= :toTs
                """,
                params
        );

        Map<String, Long> byProvider = new LinkedHashMap<>();
        namedJdbcTemplate.query(
                """
                SELECT provider, COALESCE(SUM(total_tokens), 0) AS tokens
                FROM analysis_usage
                WHERE project_id = :projectId
                  AND created_at >= :fromTs
                  AND created_at <= :toTs
                GROUP BY provider
                """,
                params,
                rs -> {
                    byProvider.put(rs.getString("provider"), rs.getLong("tokens"));
                }
        );

        BigDecimal totalCost = usageAgg.get("total_cost") instanceof BigDecimal bd
                ? bd
                : BigDecimal.ZERO;

        return new ProjectUsageSummary(
                toLong(jobAgg.get("total_jobs")),
                toLong(jobAgg.get("completed_jobs")),
                toLong(jobAgg.get("failed_jobs")),
                toLong(usageAgg.get("total_attempts")),
                toLong(usageAgg.get("input_tokens")),
                toLong(usageAgg.get("output_tokens")),
                toLong(usageAgg.get("total_tokens")),
                totalCost,
                byProvider
        );
    }

    @Override
    public long sumMonthlyTokens(UUID projectId, Instant monthStart) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(total_tokens), 0) FROM analysis_usage WHERE project_id = ? AND created_at >= ?",
                Long.class, projectId, toUtc(monthStart)
        );
        return total != null ? total : 0L;
    }

    @Override
    public AnalysisFeedback insertFeedback(AnalysisFeedback f) {
        jdbcTemplate.update(
                """
                INSERT INTO analysis_feedback (
                    id, analysis_id, project_id, reviewer_user_id, feedback_type,
                    rating, rejected_hypothesis_id, comments, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                f.id(), f.analysisId(), f.projectId(), f.reviewerUserId(), f.feedbackType().name(),
                f.rating(), f.rejectedHypothesisId(), f.comments(), toUtc(f.createdAt()), toUtc(f.updatedAt())
        );
        return f;
    }

    @Override
    public List<AnalysisFeedback> findFeedbackByAnalysisId(UUID projectId, UUID analysisId) {
        return jdbcTemplate.query(
                """
                SELECT id, analysis_id, project_id, reviewer_user_id, feedback_type,
                       rating, rejected_hypothesis_id, comments, created_at, updated_at
                FROM analysis_feedback
                WHERE project_id = ? AND analysis_id = ?
                ORDER BY created_at DESC
                """,
                (rs, rowNum) -> new AnalysisFeedback(
                        rs.getObject("id", UUID.class),
                        rs.getObject("analysis_id", UUID.class),
                        rs.getObject("project_id", UUID.class),
                        rs.getObject("reviewer_user_id", UUID.class),
                        FeedbackType.valueOf(rs.getString("feedback_type")),
                        rs.getObject("rating", Integer.class),
                        rs.getString("rejected_hypothesis_id"),
                        rs.getString("comments"),
                        toInstant(rs, "created_at"),
                        toInstant(rs, "updated_at")
                ),
                projectId, analysisId
        );
    }

    @Override
    public Optional<ProjectAiSettings> findProjectAiSettings(UUID projectId) {
        return jdbcTemplate.query(
                """
                SELECT project_id, ai_enabled, auto_analysis_enabled, eligible_severities,
                       preferred_provider, preferred_model, monthly_token_budget,
                       max_jobs_per_day, updated_by, created_at, updated_at, version
                FROM project_ai_settings
                WHERE project_id = ?
                """,
                this::mapSettings, projectId
        ).stream().findFirst();
    }

    @Override
    public ProjectAiSettings upsertProjectAiSettings(ProjectAiSettings s) {
        String severities = String.join(",", s.eligibleSeverities());
        String prov = s.preferredProvider() != null ? s.preferredProvider().name() : null;
        return jdbcTemplate.queryForObject(
                """
                INSERT INTO project_ai_settings (
                    project_id, ai_enabled, auto_analysis_enabled, eligible_severities,
                    preferred_provider, preferred_model, monthly_token_budget,
                    max_jobs_per_day, updated_by, created_at, updated_at, version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
                ON CONFLICT (project_id) DO UPDATE SET
                    ai_enabled = EXCLUDED.ai_enabled,
                    auto_analysis_enabled = EXCLUDED.auto_analysis_enabled,
                    eligible_severities = EXCLUDED.eligible_severities,
                    preferred_provider = EXCLUDED.preferred_provider,
                    preferred_model = EXCLUDED.preferred_model,
                    monthly_token_budget = EXCLUDED.monthly_token_budget,
                    max_jobs_per_day = EXCLUDED.max_jobs_per_day,
                    updated_by = EXCLUDED.updated_by,
                    updated_at = EXCLUDED.updated_at,
                    version = project_ai_settings.version + 1
                RETURNING project_id, ai_enabled, auto_analysis_enabled, eligible_severities,
                          preferred_provider, preferred_model, monthly_token_budget,
                          max_jobs_per_day, updated_by, created_at, updated_at, version
                """,
                this::mapSettings,
                s.projectId(), s.aiEnabled(), s.autoAnalysisEnabled(), severities,
                prov, s.preferredModel(), s.monthlyTokenBudget(), s.maxJobsPerDay(),
                s.updatedBy(), toUtc(s.createdAt()), toUtc(s.updatedAt())
        );
    }

    private InvestigationJob mapJob(ResultSet rs, int rowNum) throws SQLException {
        return new InvestigationJob(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("environment"),
                InvestigationTrigger.valueOf(rs.getString("trigger_type")),
                rs.getObject("trigger_event_id", UUID.class),
                rs.getString("idempotency_key"),
                rs.getString("context_revision"),
                InvestigationType.valueOf(rs.getString("investigation_type")),
                rs.getBoolean("include_timeline"),
                rs.getBoolean("include_related_trace_logs"),
                rs.getString("request_reason"),
                rs.getObject("requested_by", UUID.class),
                InvestigationStatus.valueOf(rs.getString("status")),
                LlmProvider.valueOf(rs.getString("provider")),
                rs.getString("model_name"),
                rs.getString("prompt_version"),
                rs.getInt("attempt_count"),
                rs.getInt("max_attempts"),
                toInstant(rs, "next_attempt_at"),
                rs.getString("claimed_by"),
                rs.getObject("claim_token", UUID.class),
                toInstant(rs, "claimed_until"),
                rs.getString("correlation_id"),
                toInstant(rs, "created_at"),
                toInstant(rs, "started_at"),
                toInstant(rs, "completed_at"),
                toInstant(rs, "failed_at"),
                toInstant(rs, "cancelled_at"),
                rs.getString("failure_code"),
                rs.getString("sanitized_error_summary"),
                rs.getLong("version")
        );
    }

    private InvestigationResult mapAnalysis(ResultSet rs, int rowNum) throws SQLException {
        String json = rs.getString("result_json");
        StoredAnalysisPayload payload = deserializeStructuredPayload(json);
        return new InvestigationResult(
                rs.getObject("id", UUID.class),
                rs.getObject("job_id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                rs.getString("summary"),
                AnalysisStatus.valueOf(rs.getString("analysis_status")),
                payload.observations(),
                payload.hypotheses(),
                payload.recommendations(),
                payload.missingEvidence(),
                payload.limitations(),
                payload.relatedHistoricalIncidents(),
                LlmProvider.valueOf(rs.getString("provider")),
                rs.getString("model_name"),
                rs.getString("prompt_version"),
                rs.getString("context_hash"),
                rs.getBoolean("context_truncated"),
                toInstant(rs, "created_at")
        );
    }

    private ProjectAiSettings mapSettings(ResultSet rs, int rowNum) throws SQLException {
        String sevRaw = rs.getString("eligible_severities");
        Set<String> severities = (sevRaw == null || sevRaw.isBlank())
                ? Set.of()
                : Arrays.stream(sevRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        String provRaw = rs.getString("preferred_provider");
        return new ProjectAiSettings(
                rs.getObject("project_id", UUID.class),
                rs.getBoolean("ai_enabled"),
                rs.getBoolean("auto_analysis_enabled"),
                severities,
                provRaw != null ? LlmProvider.valueOf(provRaw) : null,
                rs.getString("preferred_model"),
                rs.getObject("monthly_token_budget", Long.class),
                rs.getInt("max_jobs_per_day"),
                rs.getObject("updated_by", UUID.class),
                toInstant(rs, "created_at"),
                toInstant(rs, "updated_at"),
                rs.getLong("version")
        );
    }

    private String serializeStructuredPayload(InvestigationResult r) {
        try {
            return objectMapper.writeValueAsString(new StoredAnalysisPayload(
                    r.observations(), r.hypotheses(), r.recommendations(), r.missingEvidence(), r.limitations(),
                    r.relatedHistoricalIncidents()
            ));
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize analysis structured_result", ex);
        }
    }

    private StoredAnalysisPayload deserializeStructuredPayload(String json) {
        if (json == null || json.isBlank()) {
            return new StoredAnalysisPayload(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }
        try {
            return objectMapper.readValue(json, StoredAnalysisPayload.class);
        } catch (JacksonException ex) {
            return new StoredAnalysisPayload(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
        }
    }

    private String qualifiedJobColumns(String alias) {
        return Arrays.stream(JOB_COLUMNS.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(col -> alias + "." + col)
                .collect(Collectors.joining(", "));
    }

    private long toLong(Object val) {
        return val instanceof Number n ? n.longValue() : 0L;
    }

    private OffsetDateTime toUtc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime odt = rs.getObject(col, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }

    private record StoredAnalysisPayload(
            List<InvestigationObservation> observations,
            List<RootCauseHypothesis> hypotheses,
            List<RemediationRecommendation> recommendations,
            List<String> missingEvidence,
            List<String> limitations,
            List<InvestigationResult.RelatedHistoricalIncident> relatedHistoricalIncidents
    ) {
    }
}
