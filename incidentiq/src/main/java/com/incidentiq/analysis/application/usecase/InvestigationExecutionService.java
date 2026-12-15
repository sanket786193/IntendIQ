package com.incidentiq.analysis.application.usecase;

import com.incidentiq.analysis.application.context.IncidentContextBuilder;
import com.incidentiq.analysis.application.port.in.ExecuteInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.AnalysisEventPublisherPort;
import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort.LlmProviderRequest;
import com.incidentiq.analysis.application.port.out.LlmProviderPort.LlmProviderResponse;
import com.incidentiq.analysis.application.port.out.StructuredOutputCodecPort;
import com.incidentiq.analysis.application.prompt.PromptTemplateService;
import com.incidentiq.analysis.application.prompt.PromptTemplateService.RenderedPrompt;
import com.incidentiq.analysis.application.validation.AiResponseValidator;
import com.incidentiq.analysis.application.validation.AiResponseValidator.ValidationOutcome;
import com.incidentiq.analysis.domain.event.AnalysisLifecycleDomainEvent;
import com.incidentiq.analysis.domain.exception.LlmProviderException;
import com.incidentiq.analysis.domain.model.AttemptStatus;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationAttempt;
import com.incidentiq.analysis.domain.model.InvestigationContext;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationStatus;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.TokenUsage;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes durable AI investigation jobs using three strict transaction phases:
 * <ol>
 *   <li>Transaction B: Claim job + insert attempt (no LLM call inside TX)</li>
 *   <li>External Phase: Build context, render prompt, call LLM, validate response</li>
 *   <li>Transaction C: Verify claim token, persist evidence/result/usage, emit outbox event</li>
 * </ol>
 */
@Service
public class InvestigationExecutionService implements ExecuteInvestigationUseCase {

    private static final Logger log = LoggerFactory.getLogger(InvestigationExecutionService.class);
    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final InvestigationRepositoryPort repository;
    private final IncidentContextBuilder contextBuilder;
    private final PromptTemplateService promptService;
    private final StructuredOutputCodecPort structuredCodec;
    private final List<LlmProviderPort> providers;
    private final AiResponseValidator responseValidator;
    private final CostEstimator costEstimator;
    private final AnalysisEventPublisherPort eventPublisher;
    private final AnalysisConfigPort config;
    private final AnalysisMetricsPort metrics;
    private final RecordResourceAuditUseCase auditUseCase;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public InvestigationExecutionService(
            InvestigationRepositoryPort repository,
            IncidentContextBuilder contextBuilder,
            PromptTemplateService promptService,
            StructuredOutputCodecPort structuredCodec,
            List<LlmProviderPort> providers,
            AiResponseValidator responseValidator,
            CostEstimator costEstimator,
            AnalysisEventPublisherPort eventPublisher,
            AnalysisConfigPort config,
            AnalysisMetricsPort metrics,
            RecordResourceAuditUseCase auditUseCase,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.repository = repository;
        this.contextBuilder = contextBuilder;
        this.promptService = promptService;
        this.structuredCodec = structuredCodec;
        this.providers = providers;
        this.responseValidator = responseValidator;
        this.costEstimator = costEstimator;
        this.eventPublisher = eventPublisher;
        this.config = config;
        this.metrics = metrics;
        this.auditUseCase = auditUseCase;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Override
    public int processPendingBatch(String workerId) {
        if (!config.isAiEnabled()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.jobLeaseDuration());

        List<ClaimedWork> claimed = transactionTemplate.execute(status -> {
            List<InvestigationJob> jobs = repository.claimPendingBatch(
                    workerId, token, now, leaseUntil, config.maxConcurrentJobs()
            );
            return jobs.stream().map(job -> createAttempt(job, now)).toList();
        });
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }
        for (ClaimedWork work : claimed) {
            executeClaimed(work);
        }
        return claimed.size();
    }

    @Override
    public boolean executeJobById(UUID jobId, String workerId) {
        if (!config.isAiEnabled() || jobId == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.jobLeaseDuration());

        ClaimedWork work = transactionTemplate.execute(status -> repository
                .claimSpecificJob(jobId, workerId, token, now, leaseUntil)
                .map(job -> createAttempt(job, now))
                .orElse(null));
        if (work == null) {
            return false;
        }
        executeClaimed(work);
        return true;
    }

    @Override
    public int recoverExpiredLeases() {
        Instant now = Instant.now(clock);
        Integer recovered = transactionTemplate.execute(status ->
                repository.recoverExpiredLeases(now, now.plusSeconds(2), 50));
        return recovered != null ? recovered : 0;
    }

    private ClaimedWork createAttempt(InvestigationJob job, Instant now) {
        InvestigationAttempt attempt = repository.insertAttempt(new InvestigationAttempt(
                UUID.randomUUID(),
                job.getId(),
                job.getAttemptCount(),
                job.getProvider(),
                job.getModelName(),
                AttemptStatus.RUNNING,
                now,
                null,
                null,
                null,
                0,
                null,
                null
        ));
        return new ClaimedWork(job, attempt);
    }

    private void executeClaimed(ClaimedWork work) {
        InvestigationJob job = work.job();
        InvestigationAttempt attempt = work.attempt();
        UUID claimToken = job.getClaimToken();
        long startNanos = System.nanoTime();

        try {
            // External Phase (NO open database transaction)
            InvestigationContext context = contextBuilder.build(job);
            String schemaFormat = structuredCodec.schemaFormatInstructions();
            RenderedPrompt rendered = promptService.renderInvestigationPrompt(
                    job.getInvestigationType(), context, schemaFormat
            );

            LlmProviderPort adapter = resolveProvider(job.getProvider());
            List<String> evidenceIds = context.evidenceRegistry().stream()
                    .map(EvidenceReference::evidenceIdentifier)
                    .toList();

            LlmProviderRequest request = new LlmProviderRequest(
                    job.getId(),
                    job.getProjectId(),
                    job.getIncidentId(),
                    job.getProvider(),
                    job.getModelName(),
                    rendered.systemPrompt(),
                    rendered.userPrompt(),
                    config.maxOutputTokens(),
                    config.requestTimeout(),
                    config.isToolsEnabled(),
                    config.maxToolCalls(),
                    evidenceIds,
                    context.contextHash()
            );

            metrics.recordProviderRequest(job.getProvider().name());
            long providerStart = System.nanoTime();
            LlmProviderResponse response = adapter.investigate(request);
            metrics.recordProviderDuration(job.getProvider().name(), Duration.ofNanos(System.nanoTime() - providerStart));
            if (response.toolCallsCount() > 0) {
                metrics.recordToolCalls(job.getProvider().name(), response.toolCallsCount());
            }

            Instant validationNow = Instant.now(clock);
            ValidationOutcome validation = responseValidator.validateAndMap(
                    job.getId(), context, response.structuredOutput(), response.rawJson(),
                    job.getProvider(), job.getModelName(), rendered.promptVersion(), validationNow
            );

            // Bounded single response-correction pass if initial structured output failed validation
            if (!validation.valid()) {
                String snippet = response.rawJson() != null ? response.rawJson()
                        : (response.structuredOutput() != null ? structuredCodec.serialize(response.structuredOutput()) : "");
                String correctionPrompt = promptService.renderCorrectionPrompt(
                        validation.errors(), evidenceIds, snippet
                );
                LlmProviderRequest repairReq = new LlmProviderRequest(
                        job.getId(), job.getProjectId(), job.getIncidentId(), job.getProvider(),
                        job.getModelName(), rendered.systemPrompt(), correctionPrompt,
                        config.maxOutputTokens(), config.requestTimeout(), false, 0,
                        evidenceIds, context.contextHash()
                );
                LlmProviderResponse repaired = adapter.investigate(repairReq);
                validation = responseValidator.validateAndMap(
                        job.getId(), context, repaired.structuredOutput(), repaired.rawJson(),
                        job.getProvider(), job.getModelName(), rendered.promptVersion(), Instant.now(clock)
                );
                if (!validation.valid()) {
                    throw validation.toException();
                }
                response = mergeUsage(response, repaired);
            }

            // Transaction C: Verify claim lease, persist result/evidence/usage, emit ANALYSIS_COMPLETED
            InvestigationResult finalResult = validation.result();
            LlmProviderResponse finalResponse = response;
            long durationMs = Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
            Instant completedAt = Instant.now(clock);

            boolean saved = Boolean.TRUE.equals(transactionTemplate.execute(tx -> {
                InvestigationJob current = repository.findJobById(job.getProjectId(), job.getId()).orElse(null);
                if (current == null || current.getStatus() == InvestigationStatus.CANCELLED
                        || !claimToken.equals(current.getClaimToken())) {
                    repository.updateAttempt(new InvestigationAttempt(
                            attempt.id(), job.getId(), attempt.attemptNumber(), job.getProvider(),
                            job.getModelName(), AttemptStatus.CANCELLED, attempt.startedAt(), completedAt,
                            durationMs, finalResponse.providerRequestId(), finalResponse.toolCallsCount(),
                            "LEASE_LOST_OR_CANCELLED", "Stale lease or cooperative cancellation"
                    ));
                    return false;
                }

                long expectedVersion = current.getVersion();
                current.markCompleted(claimToken, completedAt);
                if (!repository.updateJobWithLeaseCheck(current, claimToken, expectedVersion)) {
                    return false;
                }

                repository.insertEvidenceBatch(context.evidenceRegistry());
                InvestigationResult persistedResult = repository.insertAnalysisIgnoringConflict(finalResult);

                repository.updateAttempt(new InvestigationAttempt(
                        attempt.id(), job.getId(), attempt.attemptNumber(), job.getProvider(),
                        job.getModelName(), AttemptStatus.SUCCEEDED, attempt.startedAt(), completedAt,
                        durationMs, finalResponse.providerRequestId(), finalResponse.toolCallsCount(),
                        null, null
                ));

                TokenUsage usage = costEstimator.buildUsageRecord(
                        attempt.id(), job.getId(), job.getProjectId(), job.getProvider(),
                        job.getModelName(), finalResponse.inputTokens(), finalResponse.outputTokens(),
                        finalResponse.totalTokens(), finalResponse.usageSource(), completedAt
                );
                repository.insertUsage(usage);

                eventPublisher.publishCompleted(new AnalysisLifecycleDomainEvent(
                        "ANALYSIS_COMPLETED",
                        current.getId(),
                        persistedResult.id(),
                        current.getIncidentId(),
                        current.getProjectId(),
                        current.getServiceId(),
                        current.getEnvironment(),
                        current.getTriggerType().name(),
                        current.getInvestigationType().name(),
                        current.getStatus().name(),
                        persistedResult.analysisStatus().name(),
                        persistedResult.hypotheses().size(),
                        null,
                        current.getAttemptCount(),
                        current.getProvider().name(),
                        current.getModelName(),
                        current.getPromptVersion(),
                        current.getVersion() + 1,
                        current.getCorrelationId(),
                        current.getTriggerEventId(),
                        completedAt
                ));

                auditUseCase.record(
                        SYSTEM_ACTOR_ID, current.getProjectId(), current.getServiceId(),
                        ResourceAuditAction.ANALYSIS_COMPLETED, "INVESTIGATION", current.getId(),
                        AuditOutcome.SUCCESS, Map.of(
                                "analysisId", persistedResult.id().toString(),
                                "analysisStatus", persistedResult.analysisStatus().name(),
                                "provider", current.getProvider().name()
                        )
                );
                return true;
            }));

            if (saved) {
                Duration queueDelay = Duration.between(job.getCreatedAt(), attempt.startedAt());
                Duration totalDur = Duration.between(job.getCreatedAt(), completedAt);
                metrics.recordJobCompleted(job.getProvider().name(), queueDelay, totalDur);
                if (finalResponse.inputTokens() != null || finalResponse.outputTokens() != null) {
                    metrics.recordTokens(
                            job.getProvider().name(),
                            finalResponse.inputTokens() != null ? finalResponse.inputTokens() : 0L,
                            finalResponse.outputTokens() != null ? finalResponse.outputTokens() : 0L
                    );
                }
            }
        } catch (Exception ex) {
            handleFailure(job, attempt, claimToken, startNanos, ex);
        }
    }

    private void handleFailure(
            InvestigationJob job,
            InvestigationAttempt attempt,
            UUID claimToken,
            long startNanos,
            Exception ex
    ) {
        boolean retryable = false;
        String failureCode = "ANALYSIS_EXECUTION_ERROR";
        Duration retryAfter = null;

        if (ex instanceof LlmProviderException lpe) {
            retryable = lpe.isRetryable();
            failureCode = lpe.getFailureCode();
            retryAfter = lpe.getRetryAfter();
            metrics.recordProviderFailure(job.getProvider().name(), failureCode);
            if ("PROVIDER_TIMEOUT".equals(failureCode)) {
                metrics.recordProviderTimeout(job.getProvider().name());
            }
        } else if (ex instanceof com.incidentiq.analysis.domain.exception.AiResponseValidationException ve) {
            failureCode = ve.getFailureCode();
            retryable = false;
        }

        String sanitizedError = ContextSanitizer.sanitizeAndBound(ex.getMessage(), 500);
        Instant now = Instant.now(clock);
        long durationMs = Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
        boolean shouldRetry = retryable && job.getAttemptCount() < job.getMaxAttempts();
        Instant nextAttemptAt = computeNextBackoff(job.getAttemptCount(), retryAfter, now);
        final String resolvedFailureCode = failureCode;

        transactionTemplate.executeWithoutResult(tx -> {
            InvestigationJob current = repository.findJobById(job.getProjectId(), job.getId()).orElse(null);
            if (current == null || current.getStatus() == InvestigationStatus.CANCELLED
                    || !claimToken.equals(current.getClaimToken())) {
                return;
            }
            long expectedVersion = current.getVersion();
            if (shouldRetry) {
                current.scheduleRetry(claimToken, resolvedFailureCode, sanitizedError, nextAttemptAt);
                repository.updateAttempt(new InvestigationAttempt(
                        attempt.id(), job.getId(), attempt.attemptNumber(), job.getProvider(),
                        job.getModelName(), AttemptStatus.FAILED_RETRYABLE, attempt.startedAt(), now,
                        durationMs, null, 0, resolvedFailureCode, sanitizedError
                ));
                if (repository.updateJobWithLeaseCheck(current, claimToken, expectedVersion)) {
                    metrics.recordJobRetried(job.getProvider().name());
                }
            } else {
                current.markFailed(claimToken, resolvedFailureCode, sanitizedError, now);
                repository.updateAttempt(new InvestigationAttempt(
                        attempt.id(), job.getId(), attempt.attemptNumber(), job.getProvider(),
                        job.getModelName(), AttemptStatus.FAILED_PERMANENT, attempt.startedAt(), now,
                        durationMs, null, 0, resolvedFailureCode, sanitizedError
                ));
                if (repository.updateJobWithLeaseCheck(current, claimToken, expectedVersion)) {
                    eventPublisher.publishFailed(new AnalysisLifecycleDomainEvent(
                            "ANALYSIS_FAILED",
                            current.getId(),
                            null,
                            current.getIncidentId(),
                            current.getProjectId(),
                            current.getServiceId(),
                            current.getEnvironment(),
                            current.getTriggerType().name(),
                            current.getInvestigationType().name(),
                            current.getStatus().name(),
                            null,
                            null,
                            resolvedFailureCode,
                            current.getAttemptCount(),
                            current.getProvider().name(),
                            current.getModelName(),
                            current.getPromptVersion(),
                            current.getVersion() + 1,
                            current.getCorrelationId(),
                            current.getTriggerEventId(),
                            now
                    ));
                    auditUseCase.record(
                            SYSTEM_ACTOR_ID, current.getProjectId(), current.getServiceId(),
                            ResourceAuditAction.ANALYSIS_FAILED, "INVESTIGATION", current.getId(),
                            AuditOutcome.FAILURE, Map.of("failureCode", resolvedFailureCode, "attempts", current.getAttemptCount())
                    );
                    metrics.recordJobFailed(job.getProvider().name(), resolvedFailureCode);
                }
            }
        });
        log.warn("Investigation jobId={} attempt={} failed code={} retryable={} willRetry={}",
                job.getId(), job.getAttemptCount(), resolvedFailureCode, retryable, shouldRetry);
    }

    private LlmProviderPort resolveProvider(LlmProvider provider) {
        return providers.stream()
                .filter(p -> p.supports(provider))
                .findFirst()
                .orElseThrow(() -> new LlmProviderException(
                        "UNSUPPORTED_PROVIDER",
                        "No LLM provider adapter registered for " + provider,
                        false,
                        null,
                        null
                ));
    }

    private Instant computeNextBackoff(int attemptCount, Duration retryAfter, Instant now) {
        if (retryAfter != null && !retryAfter.isNegative()) {
            Duration bounded = retryAfter.compareTo(config.maxBackoff()) > 0 ? config.maxBackoff() : retryAfter;
            return now.plus(bounded);
        }
        long baseMs = Math.max(50L, config.initialBackoff().toMillis());
        long maxMs = Math.max(baseMs, config.maxBackoff().toMillis());
        long exp = baseMs * (1L << Math.min(6, Math.max(0, attemptCount - 1)));
        long capped = Math.min(maxMs, exp);
        long jitter = capped > 4 ? ThreadLocalRandom.current().nextLong(0, capped / 4) : 0L;
        return now.plusMillis(capped + jitter);
    }

    private LlmProviderResponse mergeUsage(LlmProviderResponse first, LlmProviderResponse second) {
        Long in = sumNullable(first.inputTokens(), second.inputTokens());
        Long out = sumNullable(first.outputTokens(), second.outputTokens());
        Long total = sumNullable(first.totalTokens(), second.totalTokens());
        return new LlmProviderResponse(
                second.rawJson(),
                second.structuredOutput(),
                in,
                out,
                total,
                second.usageSource() != null ? second.usageSource() : first.usageSource(),
                second.providerRequestId(),
                first.toolCallsCount() + second.toolCallsCount()
        );
    }

    private Long sumNullable(Long a, Long b) {
        if (a == null) return b;
        if (b == null) return a;
        return a + b;
    }

    private record ClaimedWork(InvestigationJob job, InvestigationAttempt attempt) {
    }
}
