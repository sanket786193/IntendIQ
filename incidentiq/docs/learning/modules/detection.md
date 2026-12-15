# detection

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Classify a log for each applicable rule, serialize group state and evaluate a time window. Active episodes collect evidence. Recovery requires sustained health.

For r applicable rules sorting takes O(r log r). State locks protect the grouped window, while SQL aggregation cost depends on matching observations. Durable windows survive process restarts at the price of repeated writes. Verify the rule revision and tenant in the state key before changing grouping.

## Walk the boundary



[DetectionEngineService](../../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java)

```java
public DetectionEngineService(
@Transactional
public ProcessingStatus process(DetectionEventInput event, String topic, int partition, long offset) {
eventPublisher.publishIncidentDetected(new DetectionEpisodeCreated(
resourceAuditUseCase.record(
```



[DetectionRecoveryService](../../../src/main/java/com/incidentiq/detection/application/usecase/DetectionRecoveryService.java)

```java
public DetectionRecoveryService(
public DetectionRecoveryService(
@Transactional
public int evaluateActiveRecoveries() {
DetectionRule rule = ruleRepository.findByIdAndProjectId(state.ruleId(), state.projectId()).orElse(null);
resourceAuditUseCase.record(
domainEventPublisher.publishEvent(new DetectionEpisodeRecovered(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, audit, messaging, ingestion, project, reliability, service. Key tables touched or relied on — detection_rules, detection_observations, detection_states, detection_candidates, detection_evidence. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[DetectionHistoryController](../../../src/main/java/com/incidentiq/detection/infrastructure/web/controller/DetectionHistoryController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/detections")
@GetMapping
@GetMapping("/{candidateId}")
@GetMapping("/{candidateId}/evidence")
```

[DetectionRuleController](../../../src/main/java/com/incidentiq/detection/infrastructure/web/controller/DetectionRuleController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/detection-rules")
@PostMapping
@PostMapping("/defaults")
@GetMapping
@GetMapping("/{ruleId}")
@PatchMapping("/{ruleId}")
@PostMapping("/{ruleId}/enable")
@PostMapping("/{ruleId}/disable")
@PostMapping("/{ruleId}/archive")
@PostMapping("/{ruleId}/suppress")
@PostMapping("/{ruleId}/simulate")
```

## Design review

Classify a log for each applicable rule, serialize group state and evaluate a time window. What breaks if you collapse the boundary between DetectionEngineService and DetectionRecoveryService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A quiet service stops sending samples. Compare silence to healthy traffic and test lateness boundaries. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [DetectionAlgorithmAndFingerprintTest](../../../src/test/java/com/incidentiq/detection/DetectionAlgorithmAndFingerprintTest.java), [DetectionPipelineRecoveryAndSimulationTest](../../../src/test/java/com/incidentiq/detection/DetectionPipelineRecoveryAndSimulationTest.java), [DetectionWebSecuritySliceTest](../../../src/test/java/com/incidentiq/detection/DetectionWebSecuritySliceTest.java), [IncidentDetectionIntegrationTest](../../../src/test/java/com/incidentiq/detection/IncidentDetectionIntegrationTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [CreateDetectionRuleCommand](../../../src/main/java/com/incidentiq/detection/application/command/CreateDetectionRuleCommand.java) · application.command.CreateDetectionRuleCommand — record CreateDetectionRuleCommand
- [SimulateDetectionRuleCommand](../../../src/main/java/com/incidentiq/detection/application/command/SimulateDetectionRuleCommand.java) · application.command.SimulateDetectionRuleCommand — record SimulateDetectionRuleCommand
- [UpdateDetectionRuleCommand](../../../src/main/java/com/incidentiq/detection/application/command/UpdateDetectionRuleCommand.java) · application.command.UpdateDetectionRuleCommand — record UpdateDetectionRuleCommand
- [DetectionManagementUseCase](../../../src/main/java/com/incidentiq/detection/application/port/in/DetectionManagementUseCase.java) · application.port.in.DetectionManagementUseCase — interface DetectionManagementUseCase
- [DetectionQueryPort](../../../src/main/java/com/incidentiq/detection/application/port/in/DetectionQueryPort.java) · application.port.in.DetectionQueryPort — interface DetectionQueryPort
- [EvaluateDetectionRecoveryUseCase](../../../src/main/java/com/incidentiq/detection/application/port/in/EvaluateDetectionRecoveryUseCase.java) · application.port.in.EvaluateDetectionRecoveryUseCase — interface EvaluateDetectionRecoveryUseCase
- [ProcessDetectedLogEventUseCase](../../../src/main/java/com/incidentiq/detection/application/port/in/ProcessDetectedLogEventUseCase.java) · application.port.in.ProcessDetectedLogEventUseCase — interface ProcessDetectedLogEventUseCase
- [DetectionCandidateRepositoryPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionCandidateRepositoryPort.java) · application.port.out.DetectionCandidateRepositoryPort — interface DetectionCandidateRepositoryPort
- [DetectionConfigPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionConfigPort.java) · application.port.out.DetectionConfigPort — interface DetectionConfigPort
- [DetectionEventPublisherPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionEventPublisherPort.java) · application.port.out.DetectionEventPublisherPort — interface DetectionEventPublisherPort
- [DetectionEvidenceRepositoryPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionEvidenceRepositoryPort.java) · application.port.out.DetectionEvidenceRepositoryPort — interface DetectionEvidenceRepositoryPort
- [DetectionMetricsPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionMetricsPort.java) · application.port.out.DetectionMetricsPort — interface DetectionMetricsPort
- [DetectionObservationRepositoryPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionObservationRepositoryPort.java) · application.port.out.DetectionObservationRepositoryPort — interface DetectionObservationRepositoryPort
- [DetectionRuleRepositoryPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionRuleRepositoryPort.java) · application.port.out.DetectionRuleRepositoryPort — interface DetectionRuleRepositoryPort
- [DetectionStateRepositoryPort](../../../src/main/java/com/incidentiq/detection/application/port/out/DetectionStateRepositoryPort.java) · application.port.out.DetectionStateRepositoryPort — interface DetectionStateRepositoryPort
- [ThresholdSnapshotCodecPort](../../../src/main/java/com/incidentiq/detection/application/port/out/ThresholdSnapshotCodecPort.java) · application.port.out.ThresholdSnapshotCodecPort — interface ThresholdSnapshotCodecPort
- [ListDetectionCandidatesQuery](../../../src/main/java/com/incidentiq/detection/application/query/ListDetectionCandidatesQuery.java) · application.query.ListDetectionCandidatesQuery — record ListDetectionCandidatesQuery
- [DetectionStrategyRegistry](../../../src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java) · application.registry.DetectionStrategyRegistry — resolve
- [DetectionCandidateResult](../../../src/main/java/com/incidentiq/detection/application/result/DetectionCandidateResult.java) · application.result.DetectionCandidateResult — record DetectionCandidateResult
- [DetectionRuleResult](../../../src/main/java/com/incidentiq/detection/application/result/DetectionRuleResult.java) · application.result.DetectionRuleResult — from
- [RuleSimulationResult](../../../src/main/java/com/incidentiq/detection/application/result/RuleSimulationResult.java) · application.result.RuleSimulationResult — SimulatedDetectionSample
- [DetectionEngineService](../../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java) · application.usecase.DetectionEngineService — process
- [DetectionManagementService](../../../src/main/java/com/incidentiq/detection/application/usecase/DetectionManagementService.java) · application.usecase.DetectionManagementService — setCachePort, createRule, updateRule, enableRule, disableRule, archiveRule, suppressRule, initializeDefaultRules, getRule, listRules
- [DetectionRecoveryService](../../../src/main/java/com/incidentiq/detection/application/usecase/DetectionRecoveryService.java) · application.usecase.DetectionRecoveryService — evaluateActiveRecoveries
- [ErrorFingerprintGenerator](../../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java) · domain.algorithm.ErrorFingerprintGenerator — generateErrorFingerprint, resolveGroupingFingerprint, normalizeMessageTemplate
- [SeverityClassifier](../../../src/main/java/com/incidentiq/detection/domain/algorithm/SeverityClassifier.java) · domain.algorithm.SeverityClassifier — classify
- [SlidingWindowAggregator](../../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java) · domain.algorithm.SlidingWindowAggregator — windowStart, isInWindow, record, snapshotAt, WindowObservation, of
- [DetectionEpisodeCreated](../../../src/main/java/com/incidentiq/detection/domain/event/DetectionEpisodeCreated.java) · domain.event.DetectionEpisodeCreated — record DetectionEpisodeCreated
- [DetectionEpisodeRecovered](../../../src/main/java/com/incidentiq/detection/domain/event/DetectionEpisodeRecovered.java) · domain.event.DetectionEpisodeRecovered — record DetectionEpisodeRecovered
- [DetectionCandidateNotFoundException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionCandidateNotFoundException.java) · domain.exception.DetectionCandidateNotFoundException — class DetectionCandidateNotFoundException
- [DetectionException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionException.java) · domain.exception.DetectionException — getMachineCode
- [DetectionProcessingException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionProcessingException.java) · domain.exception.DetectionProcessingException — class DetectionProcessingException
- [DetectionRuleLimitExceededException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionRuleLimitExceededException.java) · domain.exception.DetectionRuleLimitExceededException — class DetectionRuleLimitExceededException
- [DetectionRuleNotFoundException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionRuleNotFoundException.java) · domain.exception.DetectionRuleNotFoundException — class DetectionRuleNotFoundException
- [DetectionSimulationLimitExceededException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionSimulationLimitExceededException.java) · domain.exception.DetectionSimulationLimitExceededException — class DetectionSimulationLimitExceededException
- [DetectionStateConflictException](../../../src/main/java/com/incidentiq/detection/domain/exception/DetectionStateConflictException.java) · domain.exception.DetectionStateConflictException — class DetectionStateConflictException
- [InvalidDetectionRuleException](../../../src/main/java/com/incidentiq/detection/domain/exception/InvalidDetectionRuleException.java) · domain.exception.InvalidDetectionRuleException — class InvalidDetectionRuleException
- [InvalidDetectionThresholdException](../../../src/main/java/com/incidentiq/detection/domain/exception/InvalidDetectionThresholdException.java) · domain.exception.InvalidDetectionThresholdException — class InvalidDetectionThresholdException
- [InvalidDetectionWindowException](../../../src/main/java/com/incidentiq/detection/domain/exception/InvalidDetectionWindowException.java) · domain.exception.InvalidDetectionWindowException — class InvalidDetectionWindowException
- [InvalidGroupingStrategyException](../../../src/main/java/com/incidentiq/detection/domain/exception/InvalidGroupingStrategyException.java) · domain.exception.InvalidGroupingStrategyException — class InvalidGroupingStrategyException
- [UnsupportedRuleTypeException](../../../src/main/java/com/incidentiq/detection/domain/exception/UnsupportedRuleTypeException.java) · domain.exception.UnsupportedRuleTypeException — class UnsupportedRuleTypeException
- [DetectionCandidate](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionCandidate.java) · domain.model.DetectionCandidate — record DetectionCandidate
- [DetectionEventInput](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionEventInput.java) · domain.model.DetectionEventInput — sanitizedSummary
- [DetectionEvidence](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionEvidence.java) · domain.model.DetectionEvidence — record DetectionEvidence
- [DetectionResult](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionResult.java) · domain.model.DetectionResult — notTriggered
- [DetectionRule](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionRule.java) · domain.model.DetectionRule — isApplicableTo, isSuppressedAt, primaryThresholdValue, withRevisionUpdate, withStatus, withSuppressedUntil
- [DetectionState](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionState.java) · domain.model.DetectionState — isInCooldown
- [DetectionStateStatus](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionStateStatus.java) · domain.model.DetectionStateStatus — enum DetectionStateStatus
- [DetectionWindow](../../../src/main/java/com/incidentiq/detection/domain/model/DetectionWindow.java) · domain.model.DetectionWindow — EvidenceSnapshot
- [EpisodeState](../../../src/main/java/com/incidentiq/detection/domain/model/EpisodeState.java) · domain.model.EpisodeState — enum EpisodeState
- [GroupingStrategy](../../../src/main/java/com/incidentiq/detection/domain/model/GroupingStrategy.java) · domain.model.GroupingStrategy — fromString
- [IncidentFingerprint](../../../src/main/java/com/incidentiq/detection/domain/model/IncidentFingerprint.java) · domain.model.IncidentFingerprint — record IncidentFingerprint
- [IncidentSeverity](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentSeverity.java) · domain.model.IncidentSeverity — fromString
- [RecoveryConfig](../../../src/main/java/com/incidentiq/detection/domain/model/RecoveryConfig.java) · domain.model.RecoveryConfig — defaultFor
- [RuleCondition](../../../src/main/java/com/incidentiq/detection/domain/model/RuleCondition.java) · domain.model.RuleCondition — empty, isFailureHttpStatus, effectiveFailureHttpStatuses, matchesErrorCriteria, matchesCriticalCriteria, isRequestCompletionEvent
- [RuleStatus](../../../src/main/java/com/incidentiq/detection/domain/model/RuleStatus.java) · domain.model.RuleStatus — enum RuleStatus
- [RuleType](../../../src/main/java/com/incidentiq/detection/domain/model/RuleType.java) · domain.model.RuleType — fromString
- [ThresholdConfig](../../../src/main/java/com/incidentiq/detection/domain/model/ThresholdConfig.java) · domain.model.ThresholdConfig — forErrorCount, forErrorRate, forLatency, forCriticalEvent
- [ObservationClassifier](../../../src/main/java/com/incidentiq/detection/domain/service/ObservationClassifier.java) · domain.service.ObservationClassifier — classify, ClassifiedObservation, ignored
- [CriticalEventStrategy](../../../src/main/java/com/incidentiq/detection/domain/strategy/CriticalEventStrategy.java) · domain.strategy.CriticalEventStrategy — supportedType, evaluate
- [DetectionStrategy](../../../src/main/java/com/incidentiq/detection/domain/strategy/DetectionStrategy.java) · domain.strategy.DetectionStrategy — interface DetectionStrategy
- [ErrorCountStrategy](../../../src/main/java/com/incidentiq/detection/domain/strategy/ErrorCountStrategy.java) · domain.strategy.ErrorCountStrategy — supportedType, evaluate
- [ErrorRateStrategy](../../../src/main/java/com/incidentiq/detection/domain/strategy/ErrorRateStrategy.java) · domain.strategy.ErrorRateStrategy — supportedType, evaluate
- [LatencyThresholdStrategy](../../../src/main/java/com/incidentiq/detection/domain/strategy/LatencyThresholdStrategy.java) · domain.strategy.LatencyThresholdStrategy — supportedType, evaluate
- [DetectionConfigAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/config/DetectionConfigAdapter.java) · infrastructure.config.DetectionConfigAdapter — class DetectionConfigAdapter
- [DetectionProperties](../../../src/main/java/com/incidentiq/detection/infrastructure/config/DetectionProperties.java) · infrastructure.config.DetectionProperties — isEnabled, setEnabled, getConsumer, getEventTime, getLimits, getRecovery, getRetention, getSimulation, getGroupId, setGroupId
- [DetectionKafkaConfig](../../../src/main/java/com/incidentiq/detection/infrastructure/kafka/config/DetectionKafkaConfig.java) · infrastructure.kafka.config.DetectionKafkaConfig — detectionKafkaListenerContainerFactory
- [KafkaDetectionLogConsumer](../../../src/main/java/com/incidentiq/detection/infrastructure/kafka/consumer/KafkaDetectionLogConsumer.java) · infrastructure.kafka.consumer.KafkaDetectionLogConsumer — onMessage
- [OutboxDetectionEventPublisherAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/messaging/OutboxDetectionEventPublisherAdapter.java) · infrastructure.messaging.OutboxDetectionEventPublisherAdapter — publishIncidentDetected
- [MicrometerDetectionMetricsAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/metrics/MicrometerDetectionMetricsAdapter.java) · infrastructure.metrics.MicrometerDetectionMetricsAdapter — class MicrometerDetectionMetricsAdapter
- [JdbcDetectionCandidateRepositoryAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionCandidateRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcDetectionCandidateRepositoryAdapter — findActiveByEpisodeId, findByIdAndProjectId, insertActive, updateActiveObservation, markRecovered, findPageByProject, countByProject, countAllActiveEpisodes
- [JdbcDetectionEvidenceRepositoryAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionEvidenceRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcDetectionEvidenceRepositoryAdapter — insertBoundedIfAbsent, findByCandidateId
- [JdbcDetectionObservationRepositoryAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionObservationRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcDetectionObservationRepositoryAdapter — insertIfAbsent, aggregateWindow, hasRecentServiceActivity, deleteOlderThanBatch
- [JdbcDetectionRuleRepositoryAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionRuleRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcDetectionRuleRepositoryAdapter — saveNew, update, findByIdAndProjectId, findActiveByProjectId, countNonArchivedByProjectId, existsNonArchivedByProjectIdAndName, findPageByProjectId, countByProjectId
- [JdbcDetectionStateRepositoryAdapter](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionStateRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcDetectionStateRepositoryAdapter — lockOrCreate, update, countActiveGroupsForRule, existsGroup, findActiveStates, countAllActiveStates
- [JacksonThresholdSnapshotCodec](../../../src/main/java/com/incidentiq/detection/infrastructure/persistence/mapper/JacksonThresholdSnapshotCodec.java) · infrastructure.persistence.mapper.JacksonThresholdSnapshotCodec — serializeThresholdSnapshot
- [DetectionObservationRetentionService](../../../src/main/java/com/incidentiq/detection/infrastructure/scheduler/DetectionObservationRetentionService.java) · infrastructure.scheduler.DetectionObservationRetentionService — scheduledCleanup, purgeExpiredObservations
- [DetectionRecoveryScheduler](../../../src/main/java/com/incidentiq/detection/infrastructure/scheduler/DetectionRecoveryScheduler.java) · infrastructure.scheduler.DetectionRecoveryScheduler — evaluateRecoveries
- [DetectionHistoryController](../../../src/main/java/com/incidentiq/detection/infrastructure/web/controller/DetectionHistoryController.java) · infrastructure.web.controller.DetectionHistoryController — listDetections, getDetection, getDetectionEvidence
- [DetectionRuleController](../../../src/main/java/com/incidentiq/detection/infrastructure/web/controller/DetectionRuleController.java) · infrastructure.web.controller.DetectionRuleController — createRule, initializeDefaults, listRules, getRule, updateRule, enableRule, disableRule, archiveRule, suppressRule, simulateRule
- [CreateDetectionRuleRequest](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/request/CreateDetectionRuleRequest.java) · infrastructure.web.dto.request.CreateDetectionRuleRequest — toRuleType, toGroupingStrategy, toSeverity, toRuleCondition, toThresholdConfig, toRecoveryConfig, ConditionsDto, RecoveryDto
- [SimulateDetectionRuleRequest](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/request/SimulateDetectionRuleRequest.java) · infrastructure.web.dto.request.SimulateDetectionRuleRequest — record SimulateDetectionRuleRequest
- [SuppressDetectionRuleRequest](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/request/SuppressDetectionRuleRequest.java) · infrastructure.web.dto.request.SuppressDetectionRuleRequest — record SuppressDetectionRuleRequest
- [UpdateDetectionRuleRequest](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/request/UpdateDetectionRuleRequest.java) · infrastructure.web.dto.request.UpdateDetectionRuleRequest — record UpdateDetectionRuleRequest
- [DetectionCandidateResponse](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/response/DetectionCandidateResponse.java) · infrastructure.web.dto.response.DetectionCandidateResponse — from
- [DetectionEvidenceResponse](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/response/DetectionEvidenceResponse.java) · infrastructure.web.dto.response.DetectionEvidenceResponse — from
- [DetectionRuleResponse](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/response/DetectionRuleResponse.java) · infrastructure.web.dto.response.DetectionRuleResponse — from
- [RuleSimulationResponse](../../../src/main/java/com/incidentiq/detection/infrastructure/web/dto/response/RuleSimulationResponse.java) · infrastructure.web.dto.response.RuleSimulationResponse — from
