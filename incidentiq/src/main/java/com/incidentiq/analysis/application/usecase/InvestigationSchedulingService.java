package com.incidentiq.analysis.application.usecase;

import com.incidentiq.analysis.application.command.RequestManualInvestigationCommand;
import com.incidentiq.analysis.application.command.ScheduleAutomaticInvestigationCommand;
import com.incidentiq.analysis.application.command.UpdateProjectAiSettingsCommand;
import com.incidentiq.analysis.application.port.in.ProjectAiManagementUseCase;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.AnalysisEventPublisherPort;
import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.AnalysisRateLimiterPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.IncidentSnapshot;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import com.incidentiq.analysis.application.prompt.PromptTemplateService;
import com.incidentiq.analysis.domain.event.AnalysisLifecycleDomainEvent;
import com.incidentiq.analysis.domain.exception.AnalysisAccessDeniedException;
import com.incidentiq.analysis.domain.exception.AnalysisBudgetExceededException;
import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import com.incidentiq.analysis.domain.exception.InvalidInvestigationTransitionException;
import com.incidentiq.analysis.domain.exception.InvestigationJobNotFoundException;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationStatus;
import com.incidentiq.analysis.domain.model.InvestigationType;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvestigationSchedulingService implements RequestInvestigationUseCase, ProjectAiManagementUseCase {

    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final InvestigationRepositoryPort repository;
    private final IncidentContextPort contextPort;
    private final ProjectAccessPort projectAccessPort;
    private final AnalysisEventPublisherPort eventPublisher;
    private final AnalysisConfigPort config;
    private final AnalysisRateLimiterPort rateLimiter;
    private final PromptTemplateService promptTemplateService;
    private final RecordResourceAuditUseCase auditUseCase;
    private final AnalysisMetricsPort metrics;
    private final Clock clock;

    public InvestigationSchedulingService(
            InvestigationRepositoryPort repository,
            IncidentContextPort contextPort,
            ProjectAccessPort projectAccessPort,
            AnalysisEventPublisherPort eventPublisher,
            AnalysisConfigPort config,
            AnalysisRateLimiterPort rateLimiter,
            PromptTemplateService promptTemplateService,
            RecordResourceAuditUseCase auditUseCase,
            AnalysisMetricsPort metrics,
            Clock clock
    ) {
        this.repository = repository;
        this.contextPort = contextPort;
        this.projectAccessPort = projectAccessPort;
        this.eventPublisher = eventPublisher;
        this.config = config;
        this.rateLimiter = rateLimiter;
        this.promptTemplateService = promptTemplateService;
        this.auditUseCase = auditUseCase;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Override
    @Transactional
    public SchedulingOutcome scheduleAutomatic(ScheduleAutomaticInvestigationCommand cmd) {
        if (!config.isAiEnabled() || !config.isAutomaticAnalysisEnabled()) {
            return SchedulingOutcome.SKIPPED_DISABLED;
        }
        Instant now = Instant.now(clock);
        ProjectAiSettings settings = effectiveSettings(cmd.projectId(), now);
        if (!settings.aiEnabled() || !settings.autoAnalysisEnabled()) {
            return SchedulingOutcome.SKIPPED_DISABLED;
        }
        if (!settings.isSeverityEligible(cmd.severity())) {
            return SchedulingOutcome.SKIPPED_SEVERITY;
        }

        String revision = "v" + Math.max(0L, cmd.incidentVersion());
        if (repository.findJobByAutoTrigger(cmd.incidentId(), cmd.kafkaEventId(), revision).isPresent()) {
            return SchedulingOutcome.DUPLICATE_JOB;
        }

        if (!withinBudgets(cmd.projectId(), settings, now)) {
            auditUseCase.record(
                    SYSTEM_ACTOR_ID, cmd.projectId(), cmd.serviceId(),
                    ResourceAuditAction.ANALYSIS_BUDGET_REJECTED, "INVESTIGATION", cmd.incidentId(),
                    AuditOutcome.FAILURE, Map.of("trigger", "AUTOMATIC", "incidentId", cmd.incidentId().toString())
            );
            return SchedulingOutcome.SKIPPED_DISABLED;
        }

        LlmProvider provider = settings.preferredProvider() != null ? settings.preferredProvider() : config.defaultProvider();
        String modelName = settings.preferredModel() != null && !settings.preferredModel().isBlank()
                ? settings.preferredModel()
                : config.defaultModelFor(provider);
        String promptVersion = promptTemplateService.promptVersionFor(InvestigationType.ROOT_CAUSE_ANALYSIS);

        InvestigationJob job = InvestigationJob.createAutomatic(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.incidentId(),
                cmd.serviceId(),
                cmd.environment(),
                cmd.kafkaEventId(),
                revision,
                provider,
                modelName,
                promptVersion,
                config.maxAttempts(),
                cmd.correlationId() != null ? cmd.correlationId() : MDC.get("correlationId"),
                now
        );

        InvestigationJob persisted = repository.insertJobIgnoringConflict(job);
        if (persisted == null) {
            return SchedulingOutcome.DUPLICATE_JOB;
        }

        enqueueRequestedOutbox(persisted, cmd.kafkaEventId(), now);
        auditUseCase.record(
                SYSTEM_ACTOR_ID, persisted.getProjectId(), persisted.getServiceId(),
                ResourceAuditAction.ANALYSIS_REQUESTED, "INVESTIGATION", persisted.getId(),
                AuditOutcome.SUCCESS, Map.of("trigger", "AUTOMATIC", "incidentId", persisted.getIncidentId().toString())
        );
        metrics.recordJobCreated("AUTOMATIC");
        return SchedulingOutcome.SCHEDULED;
    }

    @Override
    @Transactional
    public InvestigationJob requestManual(RequestManualInvestigationCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.REQUEST_ANALYSIS
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow AI investigations");
        }
        if (!config.isAiEnabled()) {
            throw new InvalidAnalysisInputException("AI incident investigation is disabled in system configuration");
        }

        Instant now = Instant.now(clock);
        ProjectAiSettings settings = effectiveSettings(cmd.projectId(), now);
        if (!settings.aiEnabled()) {
            throw new InvalidAnalysisInputException("AI investigation is disabled for this project");
        }

        String idempotencyKey = (cmd.idempotencyKey() == null || cmd.idempotencyKey().isBlank())
                ? null
                : cmd.idempotencyKey().trim();
        if (idempotencyKey != null) {
            if (idempotencyKey.length() > 128) {
                throw new InvalidAnalysisInputException("idempotencyKey must not exceed 128 characters");
            }
            Optional<InvestigationJob> existing = repository.findJobByManualIdempotencyKey(
                    cmd.projectId(), cmd.incidentId(), idempotencyKey
            );
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        rateLimiter.checkAndConsumeManualRequestQuota(cmd.projectId(), config.manualRateLimitPerMinute());

        IncidentSnapshot incident = contextPort.loadIncidentSnapshot(cmd.projectId(), cmd.incidentId());
        if (!withinBudgets(cmd.projectId(), settings, now)) {
            auditUseCase.record(
                    cmd.actingUserId(), cmd.projectId(), incident.serviceId(),
                    ResourceAuditAction.ANALYSIS_BUDGET_REJECTED, "INVESTIGATION", cmd.incidentId(),
                    AuditOutcome.FAILURE, Map.of("trigger", "MANUAL", "incidentId", cmd.incidentId().toString())
            );
            throw new AnalysisBudgetExceededException("Project AI investigation daily or monthly token budget exceeded");
        }

        InvestigationType type = cmd.investigationType() != null
                ? cmd.investigationType()
                : InvestigationType.ROOT_CAUSE_ANALYSIS;
        LlmProvider provider = settings.preferredProvider() != null ? settings.preferredProvider() : config.defaultProvider();
        String modelName = settings.preferredModel() != null && !settings.preferredModel().isBlank()
                ? settings.preferredModel()
                : config.defaultModelFor(provider);
        String promptVersion = promptTemplateService.promptVersionFor(type);
        String revision = "manual-" + now.toEpochMilli();
        String cleanReason = ContextSanitizer.sanitizeAndBound(cmd.reason(), 1000);

        InvestigationJob job = InvestigationJob.createManual(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.incidentId(),
                incident.serviceId(),
                incident.environment(),
                idempotencyKey,
                revision,
                type,
                cmd.includeTimeline(),
                cmd.includeRelatedTraceLogs(),
                cleanReason,
                cmd.actingUserId(),
                provider,
                modelName,
                promptVersion,
                config.maxAttempts(),
                MDC.get("correlationId"),
                now
        );

        InvestigationJob persisted = repository.insertJobIgnoringConflict(job);
        if (persisted == null && idempotencyKey != null) {
            return repository.findJobByManualIdempotencyKey(cmd.projectId(), cmd.incidentId(), idempotencyKey)
                    .orElseThrow(() -> new InvalidAnalysisInputException("Concurrent idempotency conflict"));
        }

        enqueueRequestedOutbox(persisted, null, now);
        auditUseCase.record(
                cmd.actingUserId(), persisted.getProjectId(), persisted.getServiceId(),
                ResourceAuditAction.ANALYSIS_REQUESTED, "INVESTIGATION", persisted.getId(),
                AuditOutcome.SUCCESS, Map.of("trigger", "MANUAL", "type", type.name())
        );
        metrics.recordJobCreated("MANUAL");
        return persisted;
    }

    @Override
    @Transactional(readOnly = true)
    public InvestigationJob getJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        return repository.findJobById(projectId, jobId)
                .filter(j -> incidentId.equals(j.getIncidentId()))
                .orElseThrow(() -> new InvestigationJobNotFoundException("Investigation job not found"));
    }

    @Override
    @Transactional
    public InvestigationJob cancelJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId, String reason) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.REQUEST_ANALYSIS
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow cancelling jobs");
        }
        InvestigationJob job = repository.findJobById(projectId, jobId)
                .filter(j -> incidentId.equals(j.getIncidentId()))
                .orElseThrow(() -> new InvestigationJobNotFoundException("Investigation job not found"));

        // Scoped RESPONDER check: RESPONDER can cancel own manual jobs or unassigned automatic jobs
        if (access.memberRole() == ProjectRole.RESPONDER
                && job.getRequestedBy() != null
                && !actingUserId.equals(job.getRequestedBy())) {
            throw new AnalysisAccessDeniedException("Responders may only cancel investigations they requested");
        }

        long expectedVersion = job.getVersion();
        Instant now = Instant.now(clock);
        String cleanReason = ContextSanitizer.sanitizeAndBound(reason, 500);
        job.cancel(now, cleanReason);

        if (!repository.updateJobWithExpectedVersion(job, expectedVersion)) {
            throw new InvalidInvestigationTransitionException("Investigation job was modified concurrently");
        }

        auditUseCase.record(
                actingUserId, projectId, job.getServiceId(),
                ResourceAuditAction.ANALYSIS_CANCELLED, "INVESTIGATION", job.getId(),
                AuditOutcome.SUCCESS, Map.of("status", InvestigationStatus.CANCELLED.name())
        );
        metrics.recordJobCancelled();
        return job;
    }

    @Override
    @Transactional
    public InvestigationJob retryJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.REQUEST_ANALYSIS
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow retrying investigations");
        }
        InvestigationJob prior = repository.findJobById(projectId, jobId)
                .filter(j -> incidentId.equals(j.getIncidentId()))
                .orElseThrow(() -> new InvestigationJobNotFoundException("Investigation job not found"));
        if (prior.getStatus() != InvestigationStatus.FAILED && prior.getStatus() != InvestigationStatus.CANCELLED) {
            throw new InvalidInvestigationTransitionException(
                    "Only FAILED or CANCELLED jobs can be retried via a new reanalysis job"
            );
        }

        InvestigationJob retry = requestManual(new RequestManualInvestigationCommand(
                projectId,
                incidentId,
                actingUserId,
                InvestigationType.REANALYSIS,
                prior.isIncludeTimeline(),
                prior.isIncludeRelatedTraceLogs(),
                "Manual retry of job " + prior.getId(),
                "retry-" + prior.getId() + "-" + Instant.now(clock).toEpochMilli()
        ));
        auditUseCase.record(
                actingUserId, projectId, prior.getServiceId(),
                ResourceAuditAction.ANALYSIS_RETRIED, "INVESTIGATION", retry.getId(),
                AuditOutcome.SUCCESS, Map.of("priorJobId", prior.getId().toString())
        );
        return retry;
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectAiSettings getSettings(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        return effectiveSettings(projectId, Instant.now(clock));
    }

    @Override
    @Transactional
    public ProjectAiSettings updateSettings(UpdateProjectAiSettingsCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.CONFIGURE_AI
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow AI configuration updates");
        }
        Instant now = Instant.now(clock);
        ProjectAiSettings current = effectiveSettings(cmd.projectId(), now);

        Set<String> severities = cmd.eligibleSeverities() != null && !cmd.eligibleSeverities().isEmpty()
                ? cmd.eligibleSeverities().stream().map(s -> s.trim().toUpperCase(java.util.Locale.ROOT)).collect(java.util.stream.Collectors.toSet())
                : current.eligibleSeverities();
        int maxJobs = cmd.maxJobsPerDay() != null ? cmd.maxJobsPerDay() : current.maxJobsPerDay();
        if (maxJobs < 1 || maxJobs > 5000) {
            throw new InvalidAnalysisInputException("maxJobsPerDay must be between 1 and 5000");
        }
        Long budget = cmd.monthlyTokenBudget() != null ? cmd.monthlyTokenBudget() : current.monthlyTokenBudget();
        if (budget != null && budget < 1000L) {
            throw new InvalidAnalysisInputException("monthlyTokenBudget must be >= 1000");
        }

        ProjectAiSettings updated = new ProjectAiSettings(
                cmd.projectId(),
                cmd.aiEnabled() != null ? cmd.aiEnabled() : current.aiEnabled(),
                cmd.autoAnalysisEnabled() != null ? cmd.autoAnalysisEnabled() : current.autoAnalysisEnabled(),
                severities,
                cmd.preferredProvider() != null ? cmd.preferredProvider() : current.preferredProvider(),
                cmd.preferredModel() != null ? ContextSanitizer.sanitizeAndBound(cmd.preferredModel(), 150) : current.preferredModel(),
                budget,
                maxJobs,
                cmd.actingUserId(),
                current.createdAt(),
                now,
                current.version()
        );
        ProjectAiSettings saved = repository.upsertProjectAiSettings(updated);
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), null,
                ResourceAuditAction.ANALYSIS_CONFIG_UPDATED, "PROJECT_AI_SETTINGS", cmd.projectId(),
                AuditOutcome.SUCCESS, Map.of("aiEnabled", saved.aiEnabled(), "autoEnabled", saved.autoAnalysisEnabled())
        );
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectUsageSummary getUsage(UUID projectId, UUID actingUserId, Instant from, Instant to) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_AI_USAGE);
        Instant end = to != null ? to : Instant.now(clock);
        Instant start = from != null ? from : end.minus(30, ChronoUnit.DAYS);
        if (start.isAfter(end)) {
            throw new InvalidAnalysisInputException("from must not be after to");
        }
        if (Duration.between(start, end).toDays() > 365) {
            throw new InvalidAnalysisInputException("Usage query range must not exceed 365 days");
        }
        return repository.aggregateUsage(projectId, start, end);
    }

    private ProjectAiSettings effectiveSettings(UUID projectId, Instant now) {
        return repository.findProjectAiSettings(projectId).orElseGet(() -> new ProjectAiSettings(
                projectId,
                true,
                config.isAutomaticAnalysisEnabled(),
                config.eligibleSeverities(),
                config.defaultProvider(),
                config.defaultModelFor(config.defaultProvider()),
                null,
                200,
                null,
                now,
                now,
                0L
        ));
    }

    private boolean withinBudgets(UUID projectId, ProjectAiSettings settings, Instant now) {
        Instant dayAgo = now.minus(24, ChronoUnit.HOURS);
        if (repository.countJobsCreatedSince(projectId, dayAgo) >= settings.maxJobsPerDay()) {
            return false;
        }
        if (settings.monthlyTokenBudget() != null) {
            Instant monthStart = ZonedDateTime.ofInstant(now, ZoneOffset.UTC)
                    .withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS).toInstant();
            if (repository.sumMonthlyTokens(projectId, monthStart) >= settings.monthlyTokenBudget()) {
                return false;
            }
        }
        return true;
    }

    private void enqueueRequestedOutbox(InvestigationJob job, UUID causationId, Instant now) {
        eventPublisher.publishRequested(new AnalysisLifecycleDomainEvent(
                "ANALYSIS_REQUESTED",
                job.getId(),
                null,
                job.getIncidentId(),
                job.getProjectId(),
                job.getServiceId(),
                job.getEnvironment(),
                job.getTriggerType().name(),
                job.getInvestigationType().name(),
                job.getStatus().name(),
                null,
                null,
                null,
                job.getAttemptCount(),
                job.getProvider().name(),
                job.getModelName(),
                job.getPromptVersion(),
                job.getVersion(),
                job.getCorrelationId(),
                causationId,
                now
        ));
    }
}
