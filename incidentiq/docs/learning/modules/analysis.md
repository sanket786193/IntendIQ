# analysis

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

A claimed investigation gathers bounded evidence and provider output. Validation precedes accepting a structured hypothesis. Human feedback is separate.

InvestigationExecutionService claims work transactionally. Completion calls updateJobWithLeaseCheck before recording validated analysis. The provider call must not hold the claim transaction open. Context trimming may rescan retained sections. Check both project scope and registered citations. Review uncertainty with a human.

## Walk the boundary



[InvestigationExecutionService](../../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java)

```java
public InvestigationExecutionService(
public int processPendingBatch(String workerId) {
List<ClaimedWork> claimed = transactionTemplate.execute(status -> {
List<InvestigationJob> jobs = repository.claimPendingBatch(
return jobs.stream().map(job -> createAttempt(job, now)).toList();
public boolean executeJobById(UUID jobId, String workerId) {
ClaimedWork work = transactionTemplate.execute(status -> repository
.claimSpecificJob(jobId, workerId, token, now, leaseUntil)
.map(job -> createAttempt(job, now))
public int recoverExpiredLeases() {
Integer recovered = transactionTemplate.execute(status ->
return new ClaimedWork(job, attempt);
.map(EvidenceReference::evidenceIdentifier)
boolean saved = Boolean.TRUE.equals(transactionTemplate.execute(tx -> {
eventPublisher.publishCompleted(new AnalysisLifecycleDomainEvent(
auditUseCase.record(
eventPublisher.publishFailed(new AnalysisLifecycleDomainEvent(
auditUseCase.record(
return new LlmProviderResponse(
```



[IncidentContextBuilder](../../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java)

```java
public IncidentContextBuilder(
public InvestigationContext build(InvestigationJob job) {
.map(IncidentContextPort.DetectionRuleSnapshot::name)
.map(e -> parseUuidOrNull(e.sourceResourceId()))
.map(LogSample::traceId)
.map(t -> new TimelineFact(
.map(n -> new HumanNote(
.map(r -> new HistoricalResolutionFact(
.map(InvestigationContext.CompressedLogGroup::exceptionType)
.map(InvestigationContext.CompressedLogGroup::normalizedMessage)
.map(c -> new KnowledgeCitationFact(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, audit, project, detection, incident, ingestion, service, messaging, reliability. Key tables touched or relied on — investigation_jobs, investigation_attempts, incident_analyses, analysis_feedback. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[AnalysisController](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/controller/AnalysisController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/incidents/{incidentId}/analyses")
@PostMapping
@GetMapping
@GetMapping("/{analysisId}")
@GetMapping("/{analysisId}/evidence")
@PostMapping("/{analysisId}/feedback")
@GetMapping("/{analysisId}/feedback")
@GetMapping("/jobs/{jobId}")
@PostMapping("/jobs/{jobId}/cancel")
@PostMapping("/jobs/{jobId}/retry")
```

[ProjectAiController](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/controller/ProjectAiController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/ai")
@GetMapping("/settings")
@PutMapping("/settings")
@GetMapping("/usage")
```

## Design review

A claimed investigation gathers bounded evidence and provider output. What breaks if you collapse the boundary between InvestigationExecutionService and IncidentContextBuilder? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — The provider returns a plausible invented evidence ID. Assert rejection and retain attempt diagnostics without raw prompts. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [AiAnalysisPostgresKafkaIntegrationTest](../../../src/test/java/com/incidentiq/analysis/AiAnalysisPostgresKafkaIntegrationTest.java), [AnalysisDomainAndValidationTest](../../../src/test/java/com/incidentiq/analysis/AnalysisDomainAndValidationTest.java), [AnalysisUseCasesAndEvaluationTest](../../../src/test/java/com/incidentiq/analysis/AnalysisUseCasesAndEvaluationTest.java), [AnalysisWebSecuritySliceTest](../../../src/test/java/com/incidentiq/analysis/AnalysisWebSecuritySliceTest.java), [IncidentInvestigationToolsTest](../../../src/test/java/com/incidentiq/analysis/IncidentInvestigationToolsTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [RequestManualInvestigationCommand](../../../src/main/java/com/incidentiq/analysis/application/command/RequestManualInvestigationCommand.java) · application.command.RequestManualInvestigationCommand — record RequestManualInvestigationCommand
- [ScheduleAutomaticInvestigationCommand](../../../src/main/java/com/incidentiq/analysis/application/command/ScheduleAutomaticInvestigationCommand.java) · application.command.ScheduleAutomaticInvestigationCommand — record ScheduleAutomaticInvestigationCommand
- [SubmitFeedbackCommand](../../../src/main/java/com/incidentiq/analysis/application/command/SubmitFeedbackCommand.java) · application.command.SubmitFeedbackCommand — record SubmitFeedbackCommand
- [UpdateProjectAiSettingsCommand](../../../src/main/java/com/incidentiq/analysis/application/command/UpdateProjectAiSettingsCommand.java) · application.command.UpdateProjectAiSettingsCommand — record UpdateProjectAiSettingsCommand
- [ContextEvidenceSelector](../../../src/main/java/com/incidentiq/analysis/application/context/ContextEvidenceSelector.java) · application.context.ContextEvidenceSelector — selectAndCompress, normalizeTemplate, SelectionResult
- [IncidentContextBuilder](../../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java) · application.context.IncidentContextBuilder — build
- [TokenBudgetManager](../../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java) · application.context.TokenBudgetManager — applyBudget, estimateTokens, BudgetedSections
- [EvaluationMetricsCalculator](../../../src/main/java/com/incidentiq/analysis/application/evaluation/EvaluationMetricsCalculator.java) · application.evaluation.EvaluationMetricsCalculator — evaluate, EvaluationScenario, ScenarioEvaluation, passed
- [AnalysisQueryAndFeedbackUseCase](../../../src/main/java/com/incidentiq/analysis/application/port/in/AnalysisQueryAndFeedbackUseCase.java) · application.port.in.AnalysisQueryAndFeedbackUseCase — interface AnalysisQueryAndFeedbackUseCase
- [ExecuteInvestigationUseCase](../../../src/main/java/com/incidentiq/analysis/application/port/in/ExecuteInvestigationUseCase.java) · application.port.in.ExecuteInvestigationUseCase — interface ExecuteInvestigationUseCase
- [IncidentToolQueryUseCase](../../../src/main/java/com/incidentiq/analysis/application/port/in/IncidentToolQueryUseCase.java) · application.port.in.IncidentToolQueryUseCase — interface IncidentToolQueryUseCase
- [ProjectAiManagementUseCase](../../../src/main/java/com/incidentiq/analysis/application/port/in/ProjectAiManagementUseCase.java) · application.port.in.ProjectAiManagementUseCase — interface ProjectAiManagementUseCase
- [RequestInvestigationUseCase](../../../src/main/java/com/incidentiq/analysis/application/port/in/RequestInvestigationUseCase.java) · application.port.in.RequestInvestigationUseCase — interface RequestInvestigationUseCase
- [AnalysisConfigPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/AnalysisConfigPort.java) · application.port.out.AnalysisConfigPort — interface AnalysisConfigPort
- [AnalysisEventPublisherPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/AnalysisEventPublisherPort.java) · application.port.out.AnalysisEventPublisherPort — interface AnalysisEventPublisherPort
- [AnalysisMetricsPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/AnalysisMetricsPort.java) · application.port.out.AnalysisMetricsPort — interface AnalysisMetricsPort
- [AnalysisRateLimiterPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/AnalysisRateLimiterPort.java) · application.port.out.AnalysisRateLimiterPort — interface AnalysisRateLimiterPort
- [HistoricalContextPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/HistoricalContextPort.java) · application.port.out.HistoricalContextPort — empty
- [IncidentContextPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/IncidentContextPort.java) · application.port.out.IncidentContextPort — interface IncidentContextPort
- [InvestigationRepositoryPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/InvestigationRepositoryPort.java) · application.port.out.InvestigationRepositoryPort — interface InvestigationRepositoryPort
- [LlmProviderPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/LlmProviderPort.java) · application.port.out.LlmProviderPort — interface LlmProviderPort
- [PromptTemplatePort](../../../src/main/java/com/incidentiq/analysis/application/port/out/PromptTemplatePort.java) · application.port.out.PromptTemplatePort — interface PromptTemplatePort
- [StructuredOutputCodecPort](../../../src/main/java/com/incidentiq/analysis/application/port/out/StructuredOutputCodecPort.java) · application.port.out.StructuredOutputCodecPort — interface StructuredOutputCodecPort
- [PromptTemplateService](../../../src/main/java/com/incidentiq/analysis/application/prompt/PromptTemplateService.java) · application.prompt.PromptTemplateService — promptVersionFor, renderInvestigationPrompt, renderCorrectionPrompt, RenderedPrompt
- [StructuredAiOutput](../../../src/main/java/com/incidentiq/analysis/application/result/StructuredAiOutput.java) · application.result.StructuredAiOutput — ObservationDto, HypothesisDto, RecommendationDto, RelatedHistoricalIncidentDto
- [AnalysisQueryAndFeedbackService](../../../src/main/java/com/incidentiq/analysis/application/usecase/AnalysisQueryAndFeedbackService.java) · application.usecase.AnalysisQueryAndFeedbackService — listAnalyses, getAnalysis, getAnalysisEvidence, submitFeedback, listFeedback, getIncidentDetails, getIncidentEvidence, searchIncidentLogs, getDetectionRuleDetails, getServiceMetadata
- [CostEstimator](../../../src/main/java/com/incidentiq/analysis/application/usecase/CostEstimator.java) · application.usecase.CostEstimator — buildUsageRecord
- [InvestigationExecutionService](../../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java) · application.usecase.InvestigationExecutionService — processPendingBatch, executeJobById, recoverExpiredLeases
- [InvestigationSchedulingService](../../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationSchedulingService.java) · application.usecase.InvestigationSchedulingService — scheduleAutomatic, requestManual, getJob, cancelJob, retryJob, getSettings, updateSettings, getUsage
- [AiResponseValidator](../../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java) · application.validation.AiResponseValidator — validateAndMap, ValidationOutcome, toException
- [AnalysisLifecycleDomainEvent](../../../src/main/java/com/incidentiq/analysis/domain/event/AnalysisLifecycleDomainEvent.java) · domain.event.AnalysisLifecycleDomainEvent — record AnalysisLifecycleDomainEvent
- [AiResponseValidationException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AiResponseValidationException.java) · domain.exception.AiResponseValidationException — getFailureCode
- [AnalysisAccessDeniedException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AnalysisAccessDeniedException.java) · domain.exception.AnalysisAccessDeniedException — class AnalysisAccessDeniedException
- [AnalysisBudgetExceededException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AnalysisBudgetExceededException.java) · domain.exception.AnalysisBudgetExceededException — class AnalysisBudgetExceededException
- [AnalysisException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AnalysisException.java) · domain.exception.AnalysisException — class AnalysisException
- [AnalysisNotFoundException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AnalysisNotFoundException.java) · domain.exception.AnalysisNotFoundException — class AnalysisNotFoundException
- [AnalysisVersionConflictException](../../../src/main/java/com/incidentiq/analysis/domain/exception/AnalysisVersionConflictException.java) · domain.exception.AnalysisVersionConflictException — class AnalysisVersionConflictException
- [InvalidAnalysisInputException](../../../src/main/java/com/incidentiq/analysis/domain/exception/InvalidAnalysisInputException.java) · domain.exception.InvalidAnalysisInputException — class InvalidAnalysisInputException
- [InvalidInvestigationTransitionException](../../../src/main/java/com/incidentiq/analysis/domain/exception/InvalidInvestigationTransitionException.java) · domain.exception.InvalidInvestigationTransitionException — class InvalidInvestigationTransitionException
- [InvestigationJobNotFoundException](../../../src/main/java/com/incidentiq/analysis/domain/exception/InvestigationJobNotFoundException.java) · domain.exception.InvestigationJobNotFoundException — class InvestigationJobNotFoundException
- [LlmProviderException](../../../src/main/java/com/incidentiq/analysis/domain/exception/LlmProviderException.java) · domain.exception.LlmProviderException — isRetryable, getFailureCode, getRetryAfter
- [AnalysisFeedback](../../../src/main/java/com/incidentiq/analysis/domain/model/AnalysisFeedback.java) · domain.model.AnalysisFeedback — record AnalysisFeedback
- [AnalysisStatus](../../../src/main/java/com/incidentiq/analysis/domain/model/AnalysisStatus.java) · domain.model.AnalysisStatus — fromString
- [AttemptStatus](../../../src/main/java/com/incidentiq/analysis/domain/model/AttemptStatus.java) · domain.model.AttemptStatus — enum AttemptStatus
- [ConfidenceLevel](../../../src/main/java/com/incidentiq/analysis/domain/model/ConfidenceLevel.java) · domain.model.ConfidenceLevel — fromString
- [EvidenceReference](../../../src/main/java/com/incidentiq/analysis/domain/model/EvidenceReference.java) · domain.model.EvidenceReference — record EvidenceReference
- [FeedbackType](../../../src/main/java/com/incidentiq/analysis/domain/model/FeedbackType.java) · domain.model.FeedbackType — fromString
- [InvestigationAttempt](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationAttempt.java) · domain.model.InvestigationAttempt — record InvestigationAttempt
- [InvestigationContext](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationContext.java) · domain.model.InvestigationContext — registeredEvidenceIds, registeredKnowledgeCitationIds, DetectionSnapshot, CompressedLogGroup, TimelineFact, HumanNote, HistoricalResolutionFact, KnowledgeCitationFact
- [InvestigationJob](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationJob.java) · domain.model.InvestigationJob — createAutomatic, createManual, claim, markCompleted, scheduleRetry, markFailed, cancel, recoverExpiredLease, getId, getProjectId
- [InvestigationObservation](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationObservation.java) · domain.model.InvestigationObservation — record InvestigationObservation
- [InvestigationResult](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationResult.java) · domain.model.InvestigationResult — RelatedHistoricalIncident
- [InvestigationStatus](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationStatus.java) · domain.model.InvestigationStatus — isTerminal
- [InvestigationTrigger](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationTrigger.java) · domain.model.InvestigationTrigger — enum InvestigationTrigger
- [InvestigationType](../../../src/main/java/com/incidentiq/analysis/domain/model/InvestigationType.java) · domain.model.InvestigationType — fromString
- [LlmProvider](../../../src/main/java/com/incidentiq/analysis/domain/model/LlmProvider.java) · domain.model.LlmProvider — fromString
- [ProjectAiSettings](../../../src/main/java/com/incidentiq/analysis/domain/model/ProjectAiSettings.java) · domain.model.ProjectAiSettings — isSeverityEligible
- [RecommendationCategory](../../../src/main/java/com/incidentiq/analysis/domain/model/RecommendationCategory.java) · domain.model.RecommendationCategory — fromString
- [RecommendationPriority](../../../src/main/java/com/incidentiq/analysis/domain/model/RecommendationPriority.java) · domain.model.RecommendationPriority — fromString
- [RemediationRecommendation](../../../src/main/java/com/incidentiq/analysis/domain/model/RemediationRecommendation.java) · domain.model.RemediationRecommendation — record RemediationRecommendation
- [RiskLevel](../../../src/main/java/com/incidentiq/analysis/domain/model/RiskLevel.java) · domain.model.RiskLevel — fromString
- [RootCauseHypothesis](../../../src/main/java/com/incidentiq/analysis/domain/model/RootCauseHypothesis.java) · domain.model.RootCauseHypothesis — record RootCauseHypothesis
- [TokenUsage](../../../src/main/java/com/incidentiq/analysis/domain/model/TokenUsage.java) · domain.model.TokenUsage — record TokenUsage
- [UsageSource](../../../src/main/java/com/incidentiq/analysis/domain/model/UsageSource.java) · domain.model.UsageSource — enum UsageSource
- [InvestigationTransitionPolicy](../../../src/main/java/com/incidentiq/analysis/domain/policy/InvestigationTransitionPolicy.java) · domain.policy.InvestigationTransitionPolicy — isTransitionAllowed, validateTransition
- [ContextSanitizer](../../../src/main/java/com/incidentiq/analysis/domain/service/ContextSanitizer.java) · domain.service.ContextSanitizer — sanitizeAndBound, containsUnsanitizedSecret
- [JacksonStructuredOutputCodecAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/ai/mapper/JacksonStructuredOutputCodecAdapter.java) · infrastructure.ai.mapper.JacksonStructuredOutputCodecAdapter — jsonSchema, schemaFormatInstructions, parse, serialize
- [OllamaProviderAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/ai/ollama/OllamaProviderAdapter.java) · infrastructure.ai.ollama.OllamaProviderAdapter — supports, investigate
- [OpenAiProviderAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java) · infrastructure.ai.openai.OpenAiProviderAdapter — supports, investigate
- [DeterministicTestLlmProviderAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/ai/test/DeterministicTestLlmProviderAdapter.java) · infrastructure.ai.test.DeterministicTestLlmProviderAdapter — setMode, reset, supports, investigate
- [IncidentInvestigationTools](../../../src/main/java/com/incidentiq/analysis/infrastructure/ai/tool/IncidentInvestigationTools.java) · infrastructure.ai.tool.IncidentInvestigationTools — createScopedTools, LimitRequest, LogSearchRequest, ToolSession, callsExecuted
- [AiAnalysisProperties](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/AiAnalysisProperties.java) · infrastructure.config.AiAnalysisProperties — isEnabled, setEnabled, getProvider, setProvider, getConsumer, getAutomaticAnalysis, getJobs, getContext, getTools, getProviderSettings
- [AnalysisConfigAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/AnalysisConfigAdapter.java) · infrastructure.config.AnalysisConfigAdapter — eligibleSeverities
- [ClasspathPromptTemplateAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/ClasspathPromptTemplateAdapter.java) · infrastructure.config.ClasspathPromptTemplateAdapter — loadTemplate
- [InMemoryAnalysisRateLimiter](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/InMemoryAnalysisRateLimiter.java) · infrastructure.config.InMemoryAnalysisRateLimiter — checkAndConsumeManualRequestQuota
- [IncidentContextAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/IncidentContextAdapter.java) · infrastructure.config.IncidentContextAdapter — loadIncidentSnapshot, loadServiceSnapshot, loadDetectionRule, loadRelevantLogs, loadLogsByIds
- [NoOpHistoricalContextAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/config/NoOpHistoricalContextAdapter.java) · infrastructure.config.NoOpHistoricalContextAdapter — findSimilarHistoricalIncidents
- [AnalysisKafkaConfig](../../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/config/AnalysisKafkaConfig.java) · infrastructure.kafka.config.AnalysisKafkaConfig — analysisKafkaListenerContainerFactory, analysisWorkerExecutor
- [KafkaAnalysisRequestedConsumer](../../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/consumer/KafkaAnalysisRequestedConsumer.java) · infrastructure.kafka.consumer.KafkaAnalysisRequestedConsumer — onMessage
- [KafkaIncidentCreatedAnalysisConsumer](../../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/consumer/KafkaIncidentCreatedAnalysisConsumer.java) · infrastructure.kafka.consumer.KafkaIncidentCreatedAnalysisConsumer — onMessage
- [OutboxAnalysisEventPublisherAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/messaging/OutboxAnalysisEventPublisherAdapter.java) · infrastructure.messaging.OutboxAnalysisEventPublisherAdapter — publishRequested, publishCompleted, publishFailed
- [MicrometerAnalysisMetricsAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/metrics/MicrometerAnalysisMetricsAdapter.java) · infrastructure.metrics.MicrometerAnalysisMetricsAdapter — recordJobCreated, recordJobCompleted, recordJobFailed, recordJobCancelled, recordJobRetried, recordProviderRequest, recordProviderFailure, recordProviderTimeout, recordProviderDuration, recordContextBuilt
- [JdbcInvestigationRepositoryAdapter](../../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcInvestigationRepositoryAdapter — insertJobIgnoringConflict, findJobById, findJobByManualIdempotencyKey, findJobByAutoTrigger, findJobsByIncident, claimPendingBatch, claimSpecificJob, recoverExpiredLeases, updateJobWithLeaseCheck, updateJobWithExpectedVersion
- [ProviderResilienceGuard](../../../src/main/java/com/incidentiq/analysis/infrastructure/resilience/ProviderResilienceGuard.java) · infrastructure.resilience.ProviderResilienceGuard — execute, classifyException, circuitStateOf, isExecutorShutdown, destroy
- [BoundedInvestigationWorkerScheduler](../../../src/main/java/com/incidentiq/analysis/infrastructure/scheduler/BoundedInvestigationWorkerScheduler.java) · infrastructure.scheduler.BoundedInvestigationWorkerScheduler — pollAndRecover
- [AnalysisController](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/controller/AnalysisController.java) · infrastructure.web.controller.AnalysisController — requestInvestigation, listAnalyses, getAnalysis, getAnalysisEvidence, submitFeedback, listFeedback, getJob, cancelJob, retryJob
- [ProjectAiController](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/controller/ProjectAiController.java) · infrastructure.web.controller.ProjectAiController — getSettings, updateSettings, getUsage
- [CancelInvestigationRequest](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/request/CancelInvestigationRequest.java) · infrastructure.web.dto.request.CancelInvestigationRequest — record CancelInvestigationRequest
- [RequestInvestigationRequest](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/request/RequestInvestigationRequest.java) · infrastructure.web.dto.request.RequestInvestigationRequest — record RequestInvestigationRequest
- [SubmitFeedbackRequest](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/request/SubmitFeedbackRequest.java) · infrastructure.web.dto.request.SubmitFeedbackRequest — record SubmitFeedbackRequest
- [UpdateProjectAiSettingsRequest](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/request/UpdateProjectAiSettingsRequest.java) · infrastructure.web.dto.request.UpdateProjectAiSettingsRequest — record UpdateProjectAiSettingsRequest
- [AnalysisEvidenceResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/AnalysisEvidenceResponse.java) · infrastructure.web.dto.response.AnalysisEvidenceResponse — from
- [AnalysisFeedbackResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/AnalysisFeedbackResponse.java) · infrastructure.web.dto.response.AnalysisFeedbackResponse — from
- [AnalysisResultResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/AnalysisResultResponse.java) · infrastructure.web.dto.response.AnalysisResultResponse — from, RelatedHistoricalItem, ObservationItem, HypothesisItem, RecommendationItem
- [InvestigationJobResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/InvestigationJobResponse.java) · infrastructure.web.dto.response.InvestigationJobResponse — from
- [ProjectAiSettingsResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/ProjectAiSettingsResponse.java) · infrastructure.web.dto.response.ProjectAiSettingsResponse — from
- [ProjectAiUsageResponse](../../../src/main/java/com/incidentiq/analysis/infrastructure/web/dto/response/ProjectAiUsageResponse.java) · infrastructure.web.dto.response.ProjectAiUsageResponse — from
