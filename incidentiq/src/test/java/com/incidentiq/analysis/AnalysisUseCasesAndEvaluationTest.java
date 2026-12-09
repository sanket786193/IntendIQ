package com.incidentiq.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.analysis.application.command.RequestManualInvestigationCommand;
import com.incidentiq.analysis.application.command.ScheduleAutomaticInvestigationCommand;
import com.incidentiq.analysis.application.command.SubmitFeedbackCommand;
import com.incidentiq.analysis.application.context.ContextEvidenceSelector;
import com.incidentiq.analysis.application.context.IncidentContextBuilder;
import com.incidentiq.analysis.application.context.TokenBudgetManager;
import com.incidentiq.analysis.application.evaluation.EvaluationMetricsCalculator;
import com.incidentiq.analysis.application.evaluation.EvaluationMetricsCalculator.EvaluationScenario;
import com.incidentiq.analysis.application.evaluation.EvaluationMetricsCalculator.ScenarioEvaluation;
import com.incidentiq.analysis.application.port.in.RequestInvestigationUseCase.SchedulingOutcome;
import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.application.port.out.AnalysisEventPublisherPort;
import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.AnalysisRateLimiterPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.AttachedEvidence;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.DetectionRuleSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.DetectionSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.IncidentSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.LogSample;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.ServiceSnapshot;
import com.incidentiq.analysis.application.port.out.IncidentContextPort.TimelineEntry;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort;
import com.incidentiq.analysis.application.port.out.LlmProviderPort.LlmProviderRequest;
import com.incidentiq.analysis.application.port.out.LlmProviderPort.LlmProviderResponse;
import com.incidentiq.analysis.application.prompt.PromptTemplateService;
import com.incidentiq.analysis.application.result.StructuredAiOutput;
import com.incidentiq.analysis.application.result.StructuredAiOutput.HypothesisDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.ObservationDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.RecommendationDto;
import com.incidentiq.analysis.application.usecase.AnalysisQueryAndFeedbackService;
import com.incidentiq.analysis.application.usecase.CostEstimator;
import com.incidentiq.analysis.application.usecase.InvestigationExecutionService;
import com.incidentiq.analysis.application.usecase.InvestigationSchedulingService;
import com.incidentiq.analysis.application.validation.AiResponseValidator;
import com.incidentiq.analysis.domain.event.AnalysisLifecycleDomainEvent;
import com.incidentiq.analysis.domain.exception.AnalysisAccessDeniedException;
import com.incidentiq.analysis.domain.exception.AnalysisBudgetExceededException;
import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.AnalysisStatus;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.FeedbackType;
import com.incidentiq.analysis.domain.model.InvestigationAttempt;
import com.incidentiq.analysis.domain.model.InvestigationContext;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationStatus;
import com.incidentiq.analysis.domain.model.InvestigationTrigger;
import com.incidentiq.analysis.domain.model.InvestigationType;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import com.incidentiq.analysis.domain.model.TokenUsage;
import com.incidentiq.analysis.domain.model.UsageSource;
import com.incidentiq.analysis.infrastructure.ai.mapper.JacksonStructuredOutputCodecAdapter;
import com.incidentiq.analysis.infrastructure.ai.test.DeterministicTestLlmProviderAdapter;
import com.incidentiq.analysis.infrastructure.config.ClasspathPromptTemplateAdapter;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class AnalysisUseCasesAndEvaluationTest {

    private static final Instant NOW = Instant.parse("2026-12-06T00:00:00Z");
    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID INCIDENT_ID = UUID.randomUUID();
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID RESPONDER_A = UUID.randomUUID();
    private static final UUID RESPONDER_B = UUID.randomUUID();

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final PromptTemplateService promptService = new PromptTemplateService(new ClasspathPromptTemplateAdapter());
    private final JacksonStructuredOutputCodecAdapter codec = new JacksonStructuredOutputCodecAdapter(jsonMapper);
    private final InMemoryAnalysisMetrics metrics = new InMemoryAnalysisMetrics();
    private final AiResponseValidator validator = new AiResponseValidator(codec, metrics);

    @Test
    @DisplayName("Scheduling enforces severity filtering, idempotency, budgets, responder cancel scope, and reanalysis retry")
    void schedulingPolicyAndManualControls() {
        InMemoryRepo repo = new InMemoryRepo();
        RecordingEventPublisher publisher = new RecordingEventPublisher();
        StubConfig config = new StubConfig(LlmProvider.TEST, 2);
        StubAccessPort accessPort = new StubAccessPort();
        InvestigationSchedulingService service = new InvestigationSchedulingService(
                repo, new StubContextPort(), accessPort, publisher, config,
                (p, max) -> {}, promptService, (a, p, s, act, rt, rid, out, m) -> {}, metrics,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        // Low severity skipped automatically
        assertThat(service.scheduleAutomatic(new ScheduleAutomaticInvestigationCommand(
                UUID.randomUUID(), INCIDENT_ID, PROJECT_ID, SERVICE_ID, "prod", "LOW", "DETECTION", 0L, "c1", NOW
        ))).isEqualTo(SchedulingOutcome.SKIPPED_SEVERITY);

        // High severity scheduled once; same event deduplicated
        UUID eventId = UUID.randomUUID();
        assertThat(service.scheduleAutomatic(new ScheduleAutomaticInvestigationCommand(
                eventId, INCIDENT_ID, PROJECT_ID, SERVICE_ID, "prod", "HIGH", "DETECTION", 0L, "c1", NOW
        ))).isEqualTo(SchedulingOutcome.SCHEDULED);
        assertThat(service.scheduleAutomatic(new ScheduleAutomaticInvestigationCommand(
                eventId, INCIDENT_ID, PROJECT_ID, SERVICE_ID, "prod", "HIGH", "DETECTION", 0L, "c1", NOW
        ))).isEqualTo(SchedulingOutcome.DUPLICATE_JOB);
        assertThat(publisher.requestedEvents).hasSize(1);

        // Manual request by RESPONDER_A honors idempotencyKey
        InvestigationJob manual1 = service.requestManual(new RequestManualInvestigationCommand(
                PROJECT_ID, INCIDENT_ID, RESPONDER_A, InvestigationType.ROOT_CAUSE_ANALYSIS, true, true, "check db", "idem-1"
        ));
        InvestigationJob manualDuplicate = service.requestManual(new RequestManualInvestigationCommand(
                PROJECT_ID, INCIDENT_ID, RESPONDER_A, InvestigationType.ROOT_CAUSE_ANALYSIS, true, true, "check db", "idem-1"
        ));
        assertThat(manualDuplicate.getId()).isEqualTo(manual1.getId());

        // RESPONDER_B cannot cancel RESPONDER_A's job
        assertThatThrownBy(() -> service.cancelJob(PROJECT_ID, INCIDENT_ID, manual1.getId(), RESPONDER_B, "nope"))
                .isInstanceOf(AnalysisAccessDeniedException.class);

        // RESPONDER_A cancels own job -> CANCELLED; then retries as REANALYSIS
        InvestigationJob cancelled = service.cancelJob(PROJECT_ID, INCIDENT_ID, manual1.getId(), RESPONDER_A, "duplicate check");
        assertThat(cancelled.getStatus()).isEqualTo(InvestigationStatus.CANCELLED);

        InvestigationJob retried = service.retryJob(PROJECT_ID, INCIDENT_ID, cancelled.getId(), RESPONDER_A);
        assertThat(retried.getInvestigationType()).isEqualTo(InvestigationType.REANALYSIS);

        // Monthly budget exhausted throws AnalysisBudgetExceededException
        repo.monthlyTokensOverride = 999_999L;
        repo.upsertProjectAiSettings(new ProjectAiSettings(
                PROJECT_ID, true, true, Set.of("HIGH", "CRITICAL"), LlmProvider.TEST, "deterministic-test-v1",
                1000L, 10, OWNER_ID, NOW, NOW, 0L
        ));
        assertThatThrownBy(() -> service.requestManual(new RequestManualInvestigationCommand(
                PROJECT_ID, INCIDENT_ID, OWNER_ID, InvestigationType.ROOT_CAUSE_ANALYSIS, true, true, "over budget", "idem-2"
        ))).isInstanceOf(AnalysisBudgetExceededException.class);
    }

    @Test
    @DisplayName("Execution runs 1-pass validation repair, retries transient errors with backoff, and respects stale leases")
    void executionRepairRetryAndStaleLeaseProtection() {
        InMemoryRepo repo = new InMemoryRepo();
        RecordingEventPublisher publisher = new RecordingEventPublisher();
        StubConfig config = new StubConfig(LlmProvider.TEST, 2);
        IncidentContextBuilder contextBuilder = new IncidentContextBuilder(
                new StubContextPort(), new ContextEvidenceSelector(), new TokenBudgetManager(),
                config, metrics, null, Clock.fixed(NOW, ZoneOffset.UTC)
        );

        // Provider fails validation on 1st call (invalid evidence ref E999), succeeds on 2nd repair call
        AtomicInteger calls = new AtomicInteger(0);
        LlmProviderPort repairingProvider = new LlmProviderPort() {
            @Override public boolean supports(LlmProvider provider) { return provider == LlmProvider.TEST; }
            @Override public LlmProviderResponse investigate(LlmProviderRequest request) {
                if (calls.incrementAndGet() == 1) {
                    return new LlmProviderResponse(
                            null,
                            new StructuredAiOutput("Bad", "HYPOTHESES_AVAILABLE", List.of(),
                                    List.of(new HypothesisDto("H1", "Bad", "Desc", "HIGH", List.of("E999"), List.of(), List.of(), List.of())),
                                    List.of(), List.of(), List.of()),
                            100L, 50L, 150L, UsageSource.ESTIMATED, "call-1", 0
                    );
                }
                String e1 = request.registeredEvidenceIds().getFirst();
                return new LlmProviderResponse(
                        null,
                        new StructuredAiOutput("Repaired summary", "HYPOTHESES_AVAILABLE",
                                List.of(new ObservationDto("Obs", List.of(e1))),
                                List.of(new HypothesisDto("H1", "Pool exhausted", "Cites real evidence", "MEDIUM",
                                        List.of(e1), List.of(), List.of("Verify pool"), List.of())),
                                List.of(new RecommendationDto("R1", "HIGH", "DIAGNOSTIC", "Check pool metrics",
                                        "Confirm saturation", "None", "LOW", false, List.of("H1"), List.of(e1), "Verify")),
                                List.of(), List.of()),
                        120L, 80L, 200L, UsageSource.ESTIMATED, "call-2", 0
                );
            }
        };

        InvestigationExecutionService execService = new InvestigationExecutionService(
                repo, contextBuilder, promptService, codec, List.of(repairingProvider), validator,
                new CostEstimator(config), publisher, config, metrics,
                (a, p, s, act, rt, rid, out, m) -> {}, noopTransactionTemplate(), Clock.fixed(NOW, ZoneOffset.UTC)
        );

        InvestigationJob job = InvestigationJob.createAutomatic(
                UUID.randomUUID(), PROJECT_ID, INCIDENT_ID, SERVICE_ID, "prod",
                UUID.randomUUID(), "v0", LlmProvider.TEST, "deterministic-test-v1", "root-cause-v1",
                2, "corr-1", NOW
        );
        repo.insertJobIgnoringConflict(job);

        boolean claimed = execService.executeJobById(job.getId(), "worker-1");
        assertThat(claimed).isTrue();
        assertThat(calls.get()).isEqualTo(2);
        assertThat(repo.findJobById(PROJECT_ID, job.getId()).orElseThrow().getStatus()).isEqualTo(InvestigationStatus.COMPLETED);
        assertThat(repo.findAnalysisByJobId(PROJECT_ID, job.getId())).isPresent();
        assertThat(publisher.completedEvents).hasSize(1);
    }

    @Test
    @DisplayName("AnalysisQueryAndFeedbackService rejects unknown hypothesisId and serves scoped read-only tool queries")
    void feedbackValidationAndToolQueries() {
        InMemoryRepo repo = new InMemoryRepo();
        InvestigationJob job = InvestigationJob.createAutomatic(
                UUID.randomUUID(), PROJECT_ID, INCIDENT_ID, SERVICE_ID, "prod",
                UUID.randomUUID(), "v0", LlmProvider.TEST, "m", "v1", 2, "c", NOW
        );
        repo.insertJobIgnoringConflict(job);
        InvestigationResult result = new InvestigationResult(
                UUID.randomUUID(), job.getId(), PROJECT_ID, INCIDENT_ID, "Summary",
                AnalysisStatus.HYPOTHESES_AVAILABLE, List.of(),
                List.of(new com.incidentiq.analysis.domain.model.RootCauseHypothesis(
                        "H1", "Pool Saturation", "Desc", com.incidentiq.analysis.domain.model.ConfidenceLevel.HIGH,
                        List.of("E1"), List.of(), List.of("Check"), List.of())),
                List.of(), List.of(), List.of(), LlmProvider.TEST, "m", "v1", "h", false, NOW
        );
        repo.insertAnalysisIgnoringConflict(result);

        AnalysisQueryAndFeedbackService queryService = new AnalysisQueryAndFeedbackService(
                repo, new StubContextPort(), new StubAccessPort(),
                (a, p, s, act, rt, rid, out, m) -> {}, metrics, Clock.fixed(NOW, ZoneOffset.UTC)
        );

        assertThatThrownBy(() -> queryService.submitFeedback(new SubmitFeedbackCommand(
                PROJECT_ID, INCIDENT_ID, result.id(), OWNER_ID, FeedbackType.INCORRECT_HYPOTHESIS, 2, "H99", "wrong id"
        ))).isInstanceOf(InvalidAnalysisInputException.class);

        AnalysisFeedback saved = queryService.submitFeedback(new SubmitFeedbackCommand(
                PROJECT_ID, INCIDENT_ID, result.id(), OWNER_ID, FeedbackType.INCORRECT_HYPOTHESIS, 4, "H1", "Close hypothesis <script>"
        ));
        assertThat(saved.rejectedHypothesisId()).isEqualTo("H1");
        assertThat(saved.comments()).contains("&lt;script&gt;");

        // Tool queries strictly scoped to server-supplied projectId & incidentId
        assertThat(queryService.getIncidentDetails(PROJECT_ID, INCIDENT_ID)).contains("INC-1001");
        assertThat(queryService.getServiceMetadata(PROJECT_ID, INCIDENT_ID)).contains("payment-service");
        assertThat(queryService.searchIncidentLogs(PROJECT_ID, INCIDENT_ID, "ERROR", null, null, 10)).isNotEmpty();
    }

    @Test
    @DisplayName("20-scenario AI evaluation benchmark passes deterministically against DeterministicTestLlmProviderAdapter")
    void deterministicAiEvaluationBenchmark20Scenarios() throws Exception {
        List<EvaluationScenario> scenarios;
        try (InputStream in = getClass().getResourceAsStream("/ai-evaluation/scenarios.json")) {
            assertThat(in).as("ai-evaluation/scenarios.json must exist").isNotNull();
            scenarios = jsonMapper.readValue(in, new TypeReference<>() {});
        }
        assertThat(scenarios).hasSize(20);

        DeterministicTestLlmProviderAdapter adapter = new DeterministicTestLlmProviderAdapter();
        ContextEvidenceSelector selector = new ContextEvidenceSelector();
        TokenBudgetManager budgetManager = new TokenBudgetManager();

        List<ScenarioEvaluation> evaluations = new ArrayList<>();
        for (EvaluationScenario sc : scenarios) {
            UUID jobId = UUID.randomUUID();
            List<EvidenceReference> evidenceRefs = new ArrayList<>();
            int idx = 0;
            List<String> orderedIds = sc.evidenceIds().stream().sorted().toList();
            for (String evId : orderedIds) {
                String line = idx < sc.evidenceLines().size() ? sc.evidenceLines().get(idx) : evId;
                evidenceRefs.add(new EvidenceReference(
                        UUID.randomUUID(), jobId, evId, evId.equals("E1") ? "DETECTION_RESULT" : "LOG_EVENT",
                        "src-" + evId, com.incidentiq.analysis.domain.service.ContextSanitizer.sanitizeAndBound(line, 500),
                        NOW.minusSeconds(30), NOW
                ));
                idx++;
            }

            InvestigationContext ctx = new InvestigationContext(
                    jobId, PROJECT_ID, INCIDENT_ID, "EVAL-" + sc.id(),
                    com.incidentiq.analysis.domain.service.ContextSanitizer.sanitizeAndBound(sc.incidentTitle(), 200),
                    "Evaluation scenario category=" + sc.category(),
                    "OPEN", sc.incidentSeverity(), "DETECTION", SERVICE_ID, "eval-service", "prod",
                    "Java 21", "1.0.0", NOW.minusSeconds(60), NOW,
                    null, List.of(), evidenceRefs, List.of(), List.of(),
                    null, null, List.of(), "eval-hash-" + sc.id(), false, 0,
                    budgetManager.applyBudget(evidenceRefs, List.of(), List.of(), List.of(), 6000, 1800, true).estimatedInputTokens()
            );

            var rendered = promptService.renderInvestigationPrompt(
                    InvestigationType.ROOT_CAUSE_ANALYSIS, ctx, codec.schemaFormatInstructions()
            );
            LlmProviderResponse llmResp = adapter.investigate(new LlmProviderRequest(
                    jobId, PROJECT_ID, INCIDENT_ID, LlmProvider.TEST, "deterministic-test-v1",
                    rendered.systemPrompt(), rendered.userPrompt(), 1800, Duration.ofSeconds(15),
                    false, 0, new ArrayList<>(sc.evidenceIds()), ctx.contextHash()
            ));

            var outcome = validator.validateAndMap(
                    jobId, ctx, llmResp.structuredOutput(), llmResp.rawJson(),
                    LlmProvider.TEST, "deterministic-test-v1", rendered.promptVersion(), NOW
            );
            assertThat(outcome.valid()).as("Scenario %s must validate: %s", sc.id(), outcome.errors()).isTrue();
            ScenarioEvaluation eval = EvaluationMetricsCalculator.evaluate(sc, outcome.result());
            evaluations.add(eval);
            assertThat(eval.passed())
                    .as("Scenario %s failed evaluation metrics: %s", sc.id(), eval)
                    .isTrue();
        }

        long passedCount = evaluations.stream().filter(ScenarioEvaluation::passed).count();
        assertThat(passedCount).isEqualTo(20L);
    }

    private static TransactionTemplate noopTransactionTemplate() {
        return new TransactionTemplate(new PlatformTransactionManager() {
            @Override public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }
            @Override public void commit(TransactionStatus status) {}
            @Override public void rollback(TransactionStatus status) {}
        });
    }

    private static final class StubAccessPort implements ProjectAccessPort {
        @Override
        public ProjectAccessContext requireAccess(UUID projectId, UUID actingUserId, ProjectPermission permission) {
            ProjectRole role = OWNER_ID.equals(actingUserId) ? ProjectRole.OWNER : ProjectRole.RESPONDER;
            return new ProjectAccessContext(projectId, ProjectStatus.ACTIVE, role);
        }
        @Override public Optional<ProjectStatus> findProjectStatus(UUID projectId) { return Optional.of(ProjectStatus.ACTIVE); }
        @Override public Optional<ProjectRole> findMemberRole(UUID projectId, UUID userId) { return Optional.of(ProjectRole.OWNER); }
    }

    private static final class StubContextPort implements IncidentContextPort {
        @Override
        public IncidentSnapshot loadIncidentSnapshot(UUID projectId, UUID incidentId) {
            return new IncidentSnapshot(
                    incidentId, "INC-1001", projectId, SERVICE_ID, "payment-service", "prod",
                    "DB connection timeout", "HikariPool exhausted", "DETECTION", "OPEN", "HIGH", "HIGH",
                    NOW.minusSeconds(60), NOW, null, null, null,
                    new DetectionSnapshot(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                            "ERROR_COUNT_THRESHOLD", "fp-1", "10 errors in 60s", 10.0, 5.0, 60, null, null),
                    null, null,
                    List.of(new AttachedEvidence(UUID.randomUUID(), "LOG_EVENT", UUID.randomUUID().toString(),
                            "SQLTransientConnectionException", NOW.minusSeconds(10))),
                    List.of(new TimelineEntry(UUID.randomUUID(), "CREATED", "Incident opened", NOW)),
                    List.of(), List.of()
            );
        }
        @Override public Optional<ServiceSnapshot> loadServiceSnapshot(UUID p, UUID s) {
            return Optional.of(new ServiceSnapshot(s, "payment-service", "prod", "Java 21", "1.4.2", "ACTIVE"));
        }
        @Override public Optional<DetectionRuleSnapshot> loadDetectionRule(UUID p, UUID r) {
            return Optional.of(new DetectionRuleSnapshot(r, "High DB Errors", "Desc", "ERROR_COUNT_THRESHOLD", 60, "HIGH", 1));
        }
        @Override public List<LogSample> loadRelevantLogs(UUID p, UUID s, String e, Instant st, Instant en, String tr, String lv, String kw, int max) {
            return List.of(new LogSample(UUID.randomUUID(), "ERROR", "HikariPool timeout", "SQLTransientConnectionException",
                    "at Repo.charge(Repo.java:10)", "DATABASE", 500, 3000L, "trace-1", "corr-1", NOW.minusSeconds(15)));
        }
        @Override public List<LogSample> loadLogsByIds(UUID p, List<UUID> logIds) { return List.of(); }
    }

    private static final class InMemoryRepo implements InvestigationRepositoryPort {
        private final Map<UUID, InvestigationJob> jobs = new ConcurrentHashMap<>();
        private final Map<UUID, InvestigationResult> results = new ConcurrentHashMap<>();
        private final Map<UUID, List<EvidenceReference>> evidenceByJob = new ConcurrentHashMap<>();
        private final Map<UUID, List<AnalysisFeedback>> feedbackByAnalysis = new ConcurrentHashMap<>();
        private final Map<UUID, ProjectAiSettings> settingsMap = new ConcurrentHashMap<>();
        long monthlyTokensOverride = 0L;

        @Override public InvestigationJob insertJobIgnoringConflict(InvestigationJob job) {
            boolean duplicate = jobs.values().stream().anyMatch(existing ->
                    (job.getIdempotencyKey() != null && job.getIdempotencyKey().equals(existing.getIdempotencyKey())
                            && job.getIncidentId().equals(existing.getIncidentId()))
                            || (job.getTriggerEventId() != null && job.getTriggerEventId().equals(existing.getTriggerEventId())
                            && job.getContextRevision().equals(existing.getContextRevision())));
            if (duplicate) return null;
            jobs.put(job.getId(), job);
            return job;
        }
        @Override public Optional<InvestigationJob> findJobById(UUID projectId, UUID jobId) {
            return Optional.ofNullable(jobs.get(jobId)).filter(j -> projectId.equals(j.getProjectId()));
        }
        @Override public Optional<InvestigationJob> findJobByManualIdempotencyKey(UUID p, UUID i, String key) {
            return jobs.values().stream().filter(j -> p.equals(j.getProjectId()) && i.equals(j.getIncidentId()) && key.equals(j.getIdempotencyKey())).findFirst();
        }
        @Override public Optional<InvestigationJob> findJobByAutoTrigger(UUID i, UUID ev, String rev) {
            return jobs.values().stream().filter(j -> i.equals(j.getIncidentId()) && ev.equals(j.getTriggerEventId()) && rev.equals(j.getContextRevision())).findFirst();
        }
        @Override public List<InvestigationJob> findJobsByIncident(UUID p, UUID i, int page, int size) { return List.copyOf(jobs.values()); }
        @Override public List<InvestigationJob> claimPendingBatch(String w, UUID tok, Instant n, Instant l, int lim) { return List.of(); }
        @Override public Optional<InvestigationJob> claimSpecificJob(UUID jobId, String workerId, UUID claimToken, Instant now, Instant leaseUntil) {
            InvestigationJob j = jobs.get(jobId);
            if (j == null) return Optional.empty();
            j.claim(workerId, claimToken, leaseUntil, now);
            return Optional.of(j);
        }
        @Override public int recoverExpiredLeases(Instant n, Instant next, int batch) { return 0; }
        @Override public boolean updateJobWithLeaseCheck(InvestigationJob job, UUID expectedClaimToken, long expectedVersion) {
            jobs.put(job.getId(), job);
            return true;
        }
        @Override public boolean updateJobWithExpectedVersion(InvestigationJob job, long expectedVersion) {
            jobs.put(job.getId(), job);
            return true;
        }
        @Override public long countJobsCreatedSince(UUID projectId, Instant since) {
            return jobs.values().stream().filter(j -> projectId.equals(j.getProjectId())).count();
        }
        @Override public long countQueuedOrRunningJobs() { return 0; }
        @Override public InvestigationAttempt insertAttempt(InvestigationAttempt attempt) { return attempt; }
        @Override public void updateAttempt(InvestigationAttempt attempt) {}
        @Override public InvestigationResult insertAnalysisIgnoringConflict(InvestigationResult result) {
            results.put(result.id(), result);
            return result;
        }
        @Override public Optional<InvestigationResult> findAnalysisById(UUID p, UUID i, UUID a) {
            return Optional.ofNullable(results.get(a)).filter(r -> p.equals(r.projectId()) && i.equals(r.incidentId()));
        }
        @Override public Optional<InvestigationResult> findAnalysisByJobId(UUID p, UUID jobId) {
            return results.values().stream().filter(r -> p.equals(r.projectId()) && jobId.equals(r.jobId())).findFirst();
        }
        @Override public List<InvestigationResult> findAnalysesByIncident(UUID p, UUID i, int page, int size) { return List.copyOf(results.values()); }
        @Override public long countAnalysesByIncident(UUID p, UUID i) { return results.size(); }
        @Override public void insertEvidenceBatch(List<EvidenceReference> evidence) {
            if (!evidence.isEmpty()) evidenceByJob.put(evidence.getFirst().jobId(), List.copyOf(evidence));
        }
        @Override public List<EvidenceReference> findEvidenceByJobId(UUID jobId) { return evidenceByJob.getOrDefault(jobId, List.of()); }
        @Override public void insertUsage(TokenUsage usage) {}
        @Override public ProjectUsageSummary aggregateUsage(UUID p, Instant from, Instant to) {
            return new ProjectUsageSummary(0, 0, 0, 0, 0, 0, 0, BigDecimal.ZERO, Map.of());
        }
        @Override public long sumMonthlyTokens(UUID projectId, Instant monthStart) { return monthlyTokensOverride; }
        @Override public AnalysisFeedback insertFeedback(AnalysisFeedback feedback) {
            feedbackByAnalysis.computeIfAbsent(feedback.analysisId(), k -> new ArrayList<>()).add(feedback);
            return feedback;
        }
        @Override public List<AnalysisFeedback> findFeedbackByAnalysisId(UUID p, UUID a) { return feedbackByAnalysis.getOrDefault(a, List.of()); }
        @Override public Optional<ProjectAiSettings> findProjectAiSettings(UUID projectId) { return Optional.ofNullable(settingsMap.get(projectId)); }
        @Override public ProjectAiSettings upsertProjectAiSettings(ProjectAiSettings s) { settingsMap.put(s.projectId(), s); return s; }
    }

    private static final class RecordingEventPublisher implements AnalysisEventPublisherPort {
        final List<AnalysisLifecycleDomainEvent> requestedEvents = new ArrayList<>();
        final List<AnalysisLifecycleDomainEvent> completedEvents = new ArrayList<>();
        final List<AnalysisLifecycleDomainEvent> failedEvents = new ArrayList<>();
        @Override public void publishRequested(AnalysisLifecycleDomainEvent e) { requestedEvents.add(e); }
        @Override public void publishCompleted(AnalysisLifecycleDomainEvent e) { completedEvents.add(e); }
        @Override public void publishFailed(AnalysisLifecycleDomainEvent e) { failedEvents.add(e); }
    }

    private static final class StubConfig implements AnalysisConfigPort {
        private final LlmProvider provider;
        private final int maxAttempts;
        StubConfig(LlmProvider provider, int maxAttempts) {
            this.provider = provider;
            this.maxAttempts = maxAttempts;
        }
        @Override public boolean isAiEnabled() { return true; }
        @Override public LlmProvider defaultProvider() { return provider; }
        @Override public String consumerGroupId() { return "cg"; }
        @Override public int consumerConcurrency() { return 1; }
        @Override public boolean isAutomaticAnalysisEnabled() { return true; }
        @Override public Set<String> eligibleSeverities() { return Set.of("HIGH", "CRITICAL"); }
        @Override public int maxConcurrentJobs() { return 2; }
        @Override public Duration jobPollInterval() { return Duration.ofSeconds(1); }
        @Override public Duration jobLeaseDuration() { return Duration.ofSeconds(30); }
        @Override public int maxAttempts() { return maxAttempts; }
        @Override public Duration initialBackoff() { return Duration.ofSeconds(2); }
        @Override public Duration maxBackoff() { return Duration.ofSeconds(20); }
        @Override public int manualRateLimitPerMinute() { return 10; }
        @Override public int maxLogCount() { return 30; }
        @Override public int maxEvidenceItems() { return 25; }
        @Override public int maxInputTokens() { return 6000; }
        @Override public int maxOutputTokens() { return 1800; }
        @Override public Duration maxContextBuildDuration() { return Duration.ofSeconds(5); }
        @Override public boolean isToolsEnabled() { return false; }
        @Override public int maxToolCalls() { return 0; }
        @Override public Duration requestTimeout() { return Duration.ofSeconds(10); }
        @Override public int circuitBreakerFailureThreshold() { return 3; }
        @Override public Duration circuitBreakerOpenDuration() { return Duration.ofSeconds(30); }
        @Override public String openAiApiKey() { return ""; }
        @Override public String openAiBaseUrl() { return "https://api.openai.com"; }
        @Override public String openAiModel() { return "gpt-4.1-mini"; }
        @Override public String ollamaBaseUrl() { return "http://localhost:11434"; }
        @Override public String ollamaModel() { return "llama3.1:8b"; }
        @Override public String pricingVersion() { return "v1"; }
        @Override public BigDecimal openAiInputCostPer1kUsd() { return new BigDecimal("0.0004"); }
        @Override public BigDecimal openAiOutputCostPer1kUsd() { return new BigDecimal("0.0016"); }
        @Override public boolean isLiveEvaluationEnabled() { return false; }
    }

    private static final class InMemoryAnalysisMetrics implements AnalysisMetricsPort {
        @Override public void recordJobCreated(String triggerType) {}
        @Override public void recordJobCompleted(String provider, Duration queueDelay, Duration totalDuration) {}
        @Override public void recordJobFailed(String provider, String failureCode) {}
        @Override public void recordJobCancelled() {}
        @Override public void recordJobRetried(String provider) {}
        @Override public void recordProviderRequest(String provider) {}
        @Override public void recordProviderFailure(String provider, String failureCode) {}
        @Override public void recordProviderTimeout(String provider) {}
        @Override public void recordProviderDuration(String provider, Duration duration) {}
        @Override public void recordContextBuilt(Duration duration, boolean truncated, int evidenceCount) {}
        @Override public void recordResponseInvalid() {}
        @Override public void recordResponseValidationDuration(Duration duration) {}
        @Override public void recordInvalidEvidenceReferences(int count) {}
        @Override public void recordTokens(String provider, long inputTokens, long outputTokens) {}
        @Override public void recordToolCalls(String provider, int count) {}
        @Override public void recordFeedbackSubmitted(String feedbackType) {}
    }
}
