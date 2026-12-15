# incident

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

An episode or manual command becomes an incident. Responders acknowledge, investigate and resolve it. Collaboration adds timeline and postmortem context.

createManualIncident coordinates the case, first response cycle and event intent. Concurrent updates check expected versions. A case view with e evidence rows costs at least O(e) to materialize. Preserve authorization before reading a project-scoped incident. A recovery event does not imply a human resolution.

## Walk the boundary



[AutomaticIncidentCreationService](../../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java)

```java
public AutomaticIncidentCreationService(
@Transactional
public ProcessingOutcome process(DetectedIncidentInput input, String topic, int partition, long offset) {
throw new InvalidIncidentInputException("Detection timestamp exceeds allowed future skew");
if (incidentRepository.findByPrimaryEpisodeId(input.episodeId()).isPresent()) {
support.publishOutboxLifecycleEvent(
@Transactional
public int recordDetectionRecovery(UUID projectId, UUID episodeId, String recoveryReason, Instant recoveredAt) {
Incident incident = incidentRepository.findByPrimaryEpisodeId(episodeId).orElse(null);
public static String buildSanitizedLogSummary(SanitizedEvidenceLog logRow) {
```



[IncidentLifecycleService](../../../src/main/java/com/incidentiq/incident/application/usecase/IncidentLifecycleService.java)

```java
public IncidentLifecycleService(
public void setCachePort(DistributedCachePort cachePort) {
@Transactional
public IncidentResult createManualIncident(CreateManualIncidentCommand command) {
ProjectAccessContext access = projectAccessPort.requireAccess(
throw new InvalidIncidentInputException("idempotencyKey must not exceed 128 characters");
Optional<Incident> existing = incidentRepository.findByManualIdempotencyKey(
throw new InvalidIncidentInputException("Cannot create incident for an ARCHIVED service");
throw new InvalidIncidentInputException("firstObservedAt exceeds allowed future skew");
Incident winner = incidentRepository.findByManualIdempotencyKey(command.projectId(), idempotencyKey)
support.publishOutboxLifecycleEvent(
@Transactional(readOnly = true)
public IncidentResult getIncident(UUID projectId, UUID incidentId, UUID actingUserId) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
Incident incident = incidentRepository.findByIdAndProjectId(incidentId, projectId)
@Transactional(readOnly = true)
public IncidentPageResult listIncidents(ListIncidentsQuery query) {
projectAccessPort.requireAccess(query.projectId(), query.actingUserId(), ProjectPermission.VIEW_INCIDENTS);
throw new InvalidIncidentInputException("createdFrom must not be after createdTo");
throw new InvalidIncidentInputException(
throw new InvalidIncidentInputException("resolvedFrom must not be after resolvedTo");
throw new InvalidIncidentInputException(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, audit, detection, ingestion, messaging, service, project, reliability, user. Key tables touched or relied on — incidents, incident_response_cycles, incident_timeline, incident_resolutions. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[IncidentCollaborationController](../../../src/main/java/com/incidentiq/incident/infrastructure/web/controller/IncidentCollaborationController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/incidents")
@GetMapping("/{incidentId}/timeline")
@GetMapping("/{incidentId}/assignments")
@GetMapping("/{incidentId}/relationships")
@GetMapping("/{incidentId}/comments")
@PostMapping("/{incidentId}/comments")
@PatchMapping("/{incidentId}/comments/{commentId}")
@DeleteMapping("/{incidentId}/comments/{commentId}")
@GetMapping("/{incidentId}/evidence")
@PostMapping("/{incidentId}/evidence")
@GetMapping("/{incidentId}/resolutions")
@GetMapping("/{incidentId}/postmortem")
@PutMapping("/{incidentId}/postmortem")
@PostMapping("/{incidentId}/relationships")
@PostMapping("/{incidentId}/merge")
```

[IncidentController](../../../src/main/java/com/incidentiq/incident/infrastructure/web/controller/IncidentController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/incidents")
@PostMapping
@GetMapping
@GetMapping("/statistics")
@GetMapping("/{incidentId}")
@PatchMapping("/{incidentId}")
@PostMapping("/{incidentId}/acknowledge")
@PostMapping("/{incidentId}/assign")
@PostMapping("/{incidentId}/unassign")
@PostMapping("/{incidentId}/investigate")
@PostMapping("/{incidentId}/severity")
@PostMapping("/{incidentId}/mitigate")
@PostMapping("/{incidentId}/resolve")
@PostMapping("/{incidentId}/reopen")
```

## Design review

An episode or manual command becomes an incident. What breaks if you collapse the boundary between AutomaticIncidentCreationService and IncidentLifecycleService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — Two operators resolve the same version. Race two writers and check response cycles as well as status. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [IncidentDomainAndStateMachineTest](../../../src/test/java/com/incidentiq/incident/IncidentDomainAndStateMachineTest.java), [IncidentLifecyclePostgresKafkaIntegrationTest](../../../src/test/java/com/incidentiq/incident/IncidentLifecyclePostgresKafkaIntegrationTest.java), [IncidentUseCasesAndCollaborationTest](../../../src/test/java/com/incidentiq/incident/IncidentUseCasesAndCollaborationTest.java), [IncidentWebSecuritySliceTest](../../../src/test/java/com/incidentiq/incident/IncidentWebSecuritySliceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [CreateManualIncidentCommand](../../../src/main/java/com/incidentiq/incident/application/command/CreateManualIncidentCommand.java) · application.command.CreateManualIncidentCommand — EvidenceRef
- [ResolveIncidentCommand](../../../src/main/java/com/incidentiq/incident/application/command/ResolveIncidentCommand.java) · application.command.ResolveIncidentCommand — record ResolveIncidentCommand
- [SavePostmortemCommand](../../../src/main/java/com/incidentiq/incident/application/command/SavePostmortemCommand.java) · application.command.SavePostmortemCommand — record SavePostmortemCommand
- [UpdateIncidentDetailsCommand](../../../src/main/java/com/incidentiq/incident/application/command/UpdateIncidentDetailsCommand.java) · application.command.UpdateIncidentDetailsCommand — record UpdateIncidentDetailsCommand
- [IncidentAiContextQueryPort](../../../src/main/java/com/incidentiq/incident/application/port/in/IncidentAiContextQueryPort.java) · application.port.in.IncidentAiContextQueryPort — interface prepared
- [IncidentCollaborationUseCase](../../../src/main/java/com/incidentiq/incident/application/port/in/IncidentCollaborationUseCase.java) · application.port.in.IncidentCollaborationUseCase — from
- [IncidentManagementUseCase](../../../src/main/java/com/incidentiq/incident/application/port/in/IncidentManagementUseCase.java) · application.port.in.IncidentManagementUseCase — interface IncidentManagementUseCase
- [ProcessDetectedIncidentUseCase](../../../src/main/java/com/incidentiq/incident/application/port/in/ProcessDetectedIncidentUseCase.java) · application.port.in.ProcessDetectedIncidentUseCase — interface ProcessDetectedIncidentUseCase
- [RecordIncidentDetectionRecoveryUseCase](../../../src/main/java/com/incidentiq/incident/application/port/in/RecordIncidentDetectionRecoveryUseCase.java) · application.port.in.RecordIncidentDetectionRecoveryUseCase — interface RecordIncidentDetectionRecoveryUseCase
- [IncidentCommentRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentCommentRepositoryPort.java) · application.port.out.IncidentCommentRepositoryPort — interface IncidentCommentRepositoryPort
- [IncidentConfigPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentConfigPort.java) · application.port.out.IncidentConfigPort — interface IncidentConfigPort
- [IncidentEventPublisherPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentEventPublisherPort.java) · application.port.out.IncidentEventPublisherPort — interface IncidentEventPublisherPort
- [IncidentEvidenceRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentEvidenceRepositoryPort.java) · application.port.out.IncidentEvidenceRepositoryPort — interface IncidentEvidenceRepositoryPort
- [IncidentMetricsPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentMetricsPort.java) · application.port.out.IncidentMetricsPort — interface IncidentMetricsPort
- [IncidentPostmortemRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentPostmortemRepositoryPort.java) · application.port.out.IncidentPostmortemRepositoryPort — interface IncidentPostmortemRepositoryPort
- [IncidentRelationshipRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentRelationshipRepositoryPort.java) · application.port.out.IncidentRelationshipRepositoryPort — interface IncidentRelationshipRepositoryPort
- [IncidentRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentRepositoryPort.java) · application.port.out.IncidentRepositoryPort — interface IncidentRepositoryPort
- [IncidentTimelineRepositoryPort](../../../src/main/java/com/incidentiq/incident/application/port/out/IncidentTimelineRepositoryPort.java) · application.port.out.IncidentTimelineRepositoryPort — interface IncidentTimelineRepositoryPort
- [ListIncidentsQuery](../../../src/main/java/com/incidentiq/incident/application/query/ListIncidentsQuery.java) · application.query.ListIncidentsQuery — record ListIncidentsQuery
- [IncidentAiContext](../../../src/main/java/com/incidentiq/incident/application/result/IncidentAiContext.java) · application.result.IncidentAiContext — DetectionContext, EvidenceItem, TimelineItem, NoteItem, RelatedIncidentItem, ResolutionItem
- [IncidentPageResult](../../../src/main/java/com/incidentiq/incident/application/result/IncidentPageResult.java) · application.result.IncidentPageResult — record IncidentPageResult
- [IncidentResult](../../../src/main/java/com/incidentiq/incident/application/result/IncidentResult.java) · application.result.IncidentResult — AssigneeSummary, DetectionSummary
- [IncidentStatisticsResult](../../../src/main/java/com/incidentiq/incident/application/result/IncidentStatisticsResult.java) · application.result.IncidentStatisticsResult — ResponseTimeDistribution
- [AutomaticIncidentCreationService](../../../src/main/java/com/incidentiq/incident/application/usecase/AutomaticIncidentCreationService.java) · application.usecase.AutomaticIncidentCreationService — process, recordDetectionRecovery, buildSanitizedLogSummary
- [IncidentCollaborationService](../../../src/main/java/com/incidentiq/incident/application/usecase/IncidentCollaborationService.java) · application.usecase.IncidentCollaborationService — listTimeline, listAssignments, listRelationships, listComments, addComment, editComment, redactComment, listEvidence, attachEvidence, listResolutions
- [IncidentCursorCodec](../../../src/main/java/com/incidentiq/incident/application/usecase/IncidentCursorCodec.java) · application.usecase.IncidentCursorCodec — encode, decode, CursorPoint
- [IncidentLifecycleService](../../../src/main/java/com/incidentiq/incident/application/usecase/IncidentLifecycleService.java) · application.usecase.IncidentLifecycleService — setCachePort, createManualIncident, getIncident, listIncidents, updateDetails, acknowledge, assign, unassign, startInvestigation, changeSeverity
- [IncidentSupportHelper](../../../src/main/java/com/incidentiq/incident/application/usecase/IncidentSupportHelper.java) · application.usecase.IncidentSupportHelper — ensureProjectActive, loadIncidentForMutation, saveMutationWithVersionCheck, appendTimeline, publishOutboxLifecycleEvent, recordAudit, toResult, toResultList, formatDisplayName, currentCorrelationId
- [IncidentLifecycleDomainEvent](../../../src/main/java/com/incidentiq/incident/domain/event/IncidentLifecycleDomainEvent.java) · domain.event.IncidentLifecycleDomainEvent — record IncidentLifecycleDomainEvent
- [IncidentAccessDeniedException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentAccessDeniedException.java) · domain.exception.IncidentAccessDeniedException — class IncidentAccessDeniedException
- [IncidentAlreadyResolvedException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentAlreadyResolvedException.java) · domain.exception.IncidentAlreadyResolvedException — class IncidentAlreadyResolvedException
- [IncidentCommentNotFoundException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentCommentNotFoundException.java) · domain.exception.IncidentCommentNotFoundException — class IncidentCommentNotFoundException
- [IncidentEvidenceNotFoundException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentEvidenceNotFoundException.java) · domain.exception.IncidentEvidenceNotFoundException — class IncidentEvidenceNotFoundException
- [IncidentException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentException.java) · domain.exception.IncidentException — class IncidentException
- [IncidentNotFoundException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentNotFoundException.java) · domain.exception.IncidentNotFoundException — class IncidentNotFoundException
- [IncidentVersionConflictException](../../../src/main/java/com/incidentiq/incident/domain/exception/IncidentVersionConflictException.java) · domain.exception.IncidentVersionConflictException — class IncidentVersionConflictException
- [InvalidIncidentAssignmentException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentAssignmentException.java) · domain.exception.InvalidIncidentAssignmentException — class InvalidIncidentAssignmentException
- [InvalidIncidentInputException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentInputException.java) · domain.exception.InvalidIncidentInputException — class InvalidIncidentInputException
- [InvalidIncidentMergeException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentMergeException.java) · domain.exception.InvalidIncidentMergeException — class InvalidIncidentMergeException
- [InvalidIncidentReopenException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentReopenException.java) · domain.exception.InvalidIncidentReopenException — class InvalidIncidentReopenException
- [InvalidIncidentSeverityException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentSeverityException.java) · domain.exception.InvalidIncidentSeverityException — class InvalidIncidentSeverityException
- [InvalidIncidentTransitionException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidIncidentTransitionException.java) · domain.exception.InvalidIncidentTransitionException — class InvalidIncidentTransitionException
- [InvalidResolutionException](../../../src/main/java/com/incidentiq/incident/domain/exception/InvalidResolutionException.java) · domain.exception.InvalidResolutionException — class InvalidResolutionException
- [ActorType](../../../src/main/java/com/incidentiq/incident/domain/model/ActorType.java) · domain.model.ActorType — enum ActorType
- [Incident](../../../src/main/java/com/incidentiq/incident/domain/model/Incident.java) · domain.model.Incident — createAutomatic, createManual, acknowledge, assign, unassign, startInvestigation, updateDetails, changeSeverity, mitigate, resolve
- [IncidentAssignment](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentAssignment.java) · domain.model.IncidentAssignment — record IncidentAssignment
- [IncidentComment](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentComment.java) · domain.model.IncidentComment — isDeleted
- [IncidentCommentType](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentCommentType.java) · domain.model.IncidentCommentType — fromString
- [IncidentDetectionLink](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentDetectionLink.java) · domain.model.IncidentDetectionLink — record IncidentDetectionLink
- [IncidentEvidence](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentEvidence.java) · domain.model.IncidentEvidence — record IncidentEvidence
- [IncidentEvidenceType](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentEvidenceType.java) · domain.model.IncidentEvidenceType — fromString
- [IncidentId](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentId.java) · domain.model.IncidentId — random, of
- [IncidentPostmortem](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentPostmortem.java) · domain.model.IncidentPostmortem — update
- [IncidentRelationship](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentRelationship.java) · domain.model.IncidentRelationship — record IncidentRelationship
- [IncidentRelationshipType](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentRelationshipType.java) · domain.model.IncidentRelationshipType — fromString
- [IncidentResolution](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentResolution.java) · domain.model.IncidentResolution — record IncidentResolution
- [IncidentResponseCycle](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentResponseCycle.java) · domain.model.IncidentResponseCycle — acknowledge, mitigate, resolve
- [IncidentSeverity](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentSeverity.java) · domain.model.IncidentSeverity — fromString
- [IncidentSource](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentSource.java) · domain.model.IncidentSource — fromString
- [IncidentStatus](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentStatus.java) · domain.model.IncidentStatus — fromString, isActiveOperational
- [IncidentTimelineEntry](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentTimelineEntry.java) · domain.model.IncidentTimelineEntry — record IncidentTimelineEntry
- [IncidentTimelineEventType](../../../src/main/java/com/incidentiq/incident/domain/model/IncidentTimelineEventType.java) · domain.model.IncidentTimelineEventType — enum IncidentTimelineEventType
- [PostmortemStatus](../../../src/main/java/com/incidentiq/incident/domain/model/PostmortemStatus.java) · domain.model.PostmortemStatus — fromString
- [ResolutionCategory](../../../src/main/java/com/incidentiq/incident/domain/model/ResolutionCategory.java) · domain.model.ResolutionCategory — fromString
- [RootCauseStatus](../../../src/main/java/com/incidentiq/incident/domain/model/RootCauseStatus.java) · domain.model.RootCauseStatus — fromString
- [IncidentTextSanitizer](../../../src/main/java/com/incidentiq/incident/domain/service/IncidentTextSanitizer.java) · domain.service.IncidentTextSanitizer — sanitizeAndBound
- [IncidentTitleGenerator](../../../src/main/java/com/incidentiq/incident/domain/service/IncidentTitleGenerator.java) · domain.service.IncidentTitleGenerator — generateTitle
- [IncidentTransitionPolicy](../../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java) · domain.state.IncidentTransitionPolicy — isTransitionAllowed, validateTransition
- [IncidentConfigAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/config/IncidentConfigAdapter.java) · infrastructure.config.IncidentConfigAdapter — class IncidentConfigAdapter
- [IncidentProperties](../../../src/main/java/com/incidentiq/incident/infrastructure/config/IncidentProperties.java) · infrastructure.config.IncidentProperties — isEnabled, setEnabled, getConsumer, getLimits, getReporting, getGroupId, setGroupId, getConcurrency, setConcurrency, getMaxTitleLength
- [IncidentKafkaConfig](../../../src/main/java/com/incidentiq/incident/infrastructure/kafka/config/IncidentKafkaConfig.java) · infrastructure.kafka.config.IncidentKafkaConfig — incidentKafkaListenerContainerFactory
- [KafkaIncidentDetectedConsumer](../../../src/main/java/com/incidentiq/incident/infrastructure/kafka/consumer/KafkaIncidentDetectedConsumer.java) · infrastructure.kafka.consumer.KafkaIncidentDetectedConsumer — onMessage
- [DetectionEpisodeRecoveryEventListener](../../../src/main/java/com/incidentiq/incident/infrastructure/messaging/DetectionEpisodeRecoveryEventListener.java) · infrastructure.messaging.DetectionEpisodeRecoveryEventListener — onDetectionEpisodeRecovered
- [OutboxIncidentEventPublisherAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/messaging/OutboxIncidentEventPublisherAdapter.java) · infrastructure.messaging.OutboxIncidentEventPublisherAdapter — publishLifecycleEvent
- [MicrometerIncidentMetricsAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/metrics/MicrometerIncidentMetricsAdapter.java) · infrastructure.metrics.MicrometerIncidentMetricsAdapter — recordCreated, recordAcknowledged, recordResolved
- [JdbcIncidentCommentRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentCommentRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentCommentRepositoryAdapter — saveNew, findByIdAndIncidentId, update, findByIncidentId, countByIncidentId
- [JdbcIncidentEvidenceRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentEvidenceRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentEvidenceRepositoryAdapter — saveIfAbsent, countByIncidentId, countByIncidentIds, findByIncidentId, transferEvidenceToTarget
- [JdbcIncidentPostmortemRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentPostmortemRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentPostmortemRepositoryAdapter — findByIncidentId, saveNew, update
- [JdbcIncidentRelationshipRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRelationshipRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentRelationshipRepositoryAdapter — saveIfAbsent, findByIncidentId
- [JdbcIncidentRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentRepositoryAdapter — nextIncidentReference, insertNew, insertManualIgnoringIdempotencyConflict, insertAutomaticIgnoringEpisodeConflict, updateWithExpectedVersion, findByIdAndProjectId, findByPrimaryEpisodeId, findByManualIdempotencyKey, findTwoLockedOrderedById, search
- [JdbcIncidentTimelineRepositoryAdapter](../../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentTimelineRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcIncidentTimelineRepositoryAdapter — append, findByIncidentId, countByIncidentId, findByIncidentIdPaged
- [IncidentCollaborationController](../../../src/main/java/com/incidentiq/incident/infrastructure/web/controller/IncidentCollaborationController.java) · infrastructure.web.controller.IncidentCollaborationController — listTimeline, listAssignments, listRelationships, listComments, addComment, editComment, redactComment, listEvidence, attachEvidence, listResolutions
- [IncidentController](../../../src/main/java/com/incidentiq/incident/infrastructure/web/controller/IncidentController.java) · infrastructure.web.controller.IncidentController — createManualIncident, listIncidents, getStatistics, getIncident, updateDetails, acknowledge, assign, unassign, startInvestigation, changeSeverity
- [AddCommentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/AddCommentRequest.java) · infrastructure.web.dto.request.AddCommentRequest — record AddCommentRequest
- [AssignIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/AssignIncidentRequest.java) · infrastructure.web.dto.request.AssignIncidentRequest — record AssignIncidentRequest
- [AttachEvidenceRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/AttachEvidenceRequest.java) · infrastructure.web.dto.request.AttachEvidenceRequest — record AttachEvidenceRequest
- [ChangeSeverityRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/ChangeSeverityRequest.java) · infrastructure.web.dto.request.ChangeSeverityRequest — record ChangeSeverityRequest
- [CreateManualIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/CreateManualIncidentRequest.java) · infrastructure.web.dto.request.CreateManualIncidentRequest — toSeverity, EvidenceRefRequest, toEvidenceType
- [EditCommentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/EditCommentRequest.java) · infrastructure.web.dto.request.EditCommentRequest — record EditCommentRequest
- [ExpectedVersionRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/ExpectedVersionRequest.java) · infrastructure.web.dto.request.ExpectedVersionRequest — record ExpectedVersionRequest
- [LinkIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/LinkIncidentRequest.java) · infrastructure.web.dto.request.LinkIncidentRequest — record LinkIncidentRequest
- [MergeIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/MergeIncidentRequest.java) · infrastructure.web.dto.request.MergeIncidentRequest — record MergeIncidentRequest
- [MitigateIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/MitigateIncidentRequest.java) · infrastructure.web.dto.request.MitigateIncidentRequest — record MitigateIncidentRequest
- [ReopenIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/ReopenIncidentRequest.java) · infrastructure.web.dto.request.ReopenIncidentRequest — record ReopenIncidentRequest
- [ResolveIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/ResolveIncidentRequest.java) · infrastructure.web.dto.request.ResolveIncidentRequest — record ResolveIncidentRequest
- [SavePostmortemRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/SavePostmortemRequest.java) · infrastructure.web.dto.request.SavePostmortemRequest — record SavePostmortemRequest
- [StartInvestigationRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/StartInvestigationRequest.java) · infrastructure.web.dto.request.StartInvestigationRequest — record StartInvestigationRequest
- [UnassignIncidentRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/UnassignIncidentRequest.java) · infrastructure.web.dto.request.UnassignIncidentRequest — record UnassignIncidentRequest
- [UpdateIncidentDetailsRequest](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/request/UpdateIncidentDetailsRequest.java) · infrastructure.web.dto.request.UpdateIncidentDetailsRequest — record UpdateIncidentDetailsRequest
- [IncidentAssignmentResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentAssignmentResponse.java) · infrastructure.web.dto.response.IncidentAssignmentResponse — from
- [IncidentCommentResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentCommentResponse.java) · infrastructure.web.dto.response.IncidentCommentResponse — from
- [IncidentEvidenceResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentEvidenceResponse.java) · infrastructure.web.dto.response.IncidentEvidenceResponse — from
- [IncidentPageResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentPageResponse.java) · infrastructure.web.dto.response.IncidentPageResponse — from
- [IncidentPostmortemResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentPostmortemResponse.java) · infrastructure.web.dto.response.IncidentPostmortemResponse — from
- [IncidentRelationshipResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentRelationshipResponse.java) · infrastructure.web.dto.response.IncidentRelationshipResponse — from
- [IncidentResolutionResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentResolutionResponse.java) · infrastructure.web.dto.response.IncidentResolutionResponse — from
- [IncidentResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentResponse.java) · infrastructure.web.dto.response.IncidentResponse — from
- [IncidentStatisticsResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentStatisticsResponse.java) · infrastructure.web.dto.response.IncidentStatisticsResponse — from
- [IncidentTimelineResponse](../../../src/main/java/com/incidentiq/incident/infrastructure/web/dto/response/IncidentTimelineResponse.java) · infrastructure.web.dto.response.IncidentTimelineResponse — from, TimelineEntryItem
