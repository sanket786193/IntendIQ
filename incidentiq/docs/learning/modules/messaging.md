# messaging

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Persist event envelopes, claim a bounded batch, publish and record results. Independent consumers claim receipts before local effects.

OutboxEnqueueService uses MANDATORY so a caller must own a transaction. Publishing uses TransactionTemplate for short claims and updates with Kafka outside. A batch of b futures costs O(b) references. Delivery is limited by the slowest join. Read F1 before promising later lifecycle publication.

## Walk the boundary



[OutboxPublishCoordinator](../../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java)

```java
public OutboxPublishCoordinator(
public OutboxPublishCoordinator(
public int recoverExpiredClaims() {
Integer recovered = transactionTemplate.execute(status ->
public int publishNextBatch(Executor executor) {
List<OutboxEvent> claimed = transactionTemplate.execute(status ->
outboxRepository.claimPendingBatch(
eventPublisher.publish(
Boolean updated = transactionTemplate.execute(status ->
Boolean updated = transactionTemplate.execute(status ->
Boolean rescheduled = transactionTemplate.execute(status ->
```



[EventProcessingService](../../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java)

```java
public EventProcessingService(
@Transactional
public ProcessingOutcome processRecord(
throw new IllegalStateException("No deserializer configured for eventType=" + header.eventType());
public enum ProcessingOutcome {
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — audit, common, reliability. Key tables touched or relied on — outbox_events, consumer_receipts, processed_log_projections. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[AdminEventReplayController](../../../src/main/java/com/incidentiq/messaging/infrastructure/replay/AdminEventReplayController.java)

```java
@RequestMapping("/api/v1/admin/messaging/replay")
@PostMapping("/{outboxEventId}")
@PreAuthorize("hasRole('ADMIN')")
```

## Design review

Persist event envelopes, claim a bounded batch, publish and record results. What breaks if you collapse the boundary between OutboxPublishCoordinator and EventProcessingService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — Kafka accepted a record but the process died. Simulate lease expiry and count committed projections. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [AdminReplayWebSecuritySliceTest](../../../src/test/java/com/incidentiq/messaging/AdminReplayWebSecuritySliceTest.java), [KafkaMessagingIntegrationTest](../../../src/test/java/com/incidentiq/messaging/KafkaMessagingIntegrationTest.java), [MessagingDomainAndCodecTest](../../../src/test/java/com/incidentiq/messaging/MessagingDomainAndCodecTest.java), [OutboxPublisherAndEventProcessingTest](../../../src/test/java/com/incidentiq/messaging/OutboxPublisherAndEventProcessingTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [EventHandler](../../../src/main/java/com/incidentiq/messaging/application/handler/EventHandler.java) · application.handler.EventHandler — interface EventHandler
- [EventHandlerRegistry](../../../src/main/java/com/incidentiq/messaging/application/handler/EventHandlerRegistry.java) · application.handler.EventHandlerRegistry — resolve
- [LogIngestedEventHandler](../../../src/main/java/com/incidentiq/messaging/application/handler/LogIngestedEventHandler.java) · application.handler.LogIngestedEventHandler — supports, payloadType, handle
- [EnqueueOutboxEventUseCase](../../../src/main/java/com/incidentiq/messaging/application/port/in/EnqueueOutboxEventUseCase.java) · application.port.in.EnqueueOutboxEventUseCase — interface EnqueueOutboxEventUseCase
- [ReplayFailedEventUseCase](../../../src/main/java/com/incidentiq/messaging/application/port/in/ReplayFailedEventUseCase.java) · application.port.in.ReplayFailedEventUseCase — interface ReplayFailedEventUseCase
- [ConsumerReceiptRepositoryPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/ConsumerReceiptRepositoryPort.java) · application.port.out.ConsumerReceiptRepositoryPort — interface ConsumerReceiptRepositoryPort
- [EventEnvelopeCodecPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/EventEnvelopeCodecPort.java) · application.port.out.EventEnvelopeCodecPort — interface EventEnvelopeCodecPort
- [EventPublisherPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/EventPublisherPort.java) · application.port.out.EventPublisherPort — interface EventPublisherPort
- [MessagingConfigPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/MessagingConfigPort.java) · application.port.out.MessagingConfigPort — interface MessagingConfigPort
- [MessagingMetricsPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/MessagingMetricsPort.java) · application.port.out.MessagingMetricsPort — interface MessagingMetricsPort
- [OutboxRepositoryPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/OutboxRepositoryPort.java) · application.port.out.OutboxRepositoryPort — interface OutboxRepositoryPort
- [ProcessedLogProjectionRepositoryPort](../../../src/main/java/com/incidentiq/messaging/application/port/out/ProcessedLogProjectionRepositoryPort.java) · application.port.out.ProcessedLogProjectionRepositoryPort — interface ProcessedLogProjectionRepositoryPort
- [EventEnvelopeValidator](../../../src/main/java/com/incidentiq/messaging/application/service/EventEnvelopeValidator.java) · application.service.EventEnvelopeValidator — validateRawSize, validateEnvelope
- [EventProcessingService](../../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java) · application.usecase.EventProcessingService — processRecord
- [EventReplayService](../../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java) · application.usecase.EventReplayService — replayFailedOutboxEvent
- [OutboxEnqueueService](../../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java) · application.usecase.OutboxEnqueueService — enqueueLogIngestedBatch, enqueueIncidentDetected, enqueueIncidentLifecycleEvent, enqueueAnalysisRequested, enqueueAnalysisCompleted, enqueueAnalysisFailed, enqueueKnowledgeIndexingRequested, enqueueKnowledgeIndexingCompleted, enqueueKnowledgeIndexingFailed, enqueueKnowledgeDocumentDeleted
- [OutboxPublishCoordinator](../../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) · application.usecase.OutboxPublishCoordinator — recoverExpiredClaims, publishNextBatch
- [DeadLetterPublicationException](../../../src/main/java/com/incidentiq/messaging/domain/exception/DeadLetterPublicationException.java) · domain.exception.DeadLetterPublicationException — class DeadLetterPublicationException
- [EventReplayException](../../../src/main/java/com/incidentiq/messaging/domain/exception/EventReplayException.java) · domain.exception.EventReplayException — class EventReplayException
- [InvalidEventEnvelopeException](../../../src/main/java/com/incidentiq/messaging/domain/exception/InvalidEventEnvelopeException.java) · domain.exception.InvalidEventEnvelopeException — class InvalidEventEnvelopeException
- [MessagingException](../../../src/main/java/com/incidentiq/messaging/domain/exception/MessagingException.java) · domain.exception.MessagingException — class MessagingException
- [NonRetryableEventException](../../../src/main/java/com/incidentiq/messaging/domain/exception/NonRetryableEventException.java) · domain.exception.NonRetryableEventException — getClassification
- [OutboxPersistenceException](../../../src/main/java/com/incidentiq/messaging/domain/exception/OutboxPersistenceException.java) · domain.exception.OutboxPersistenceException — class OutboxPersistenceException
- [RetryableEventProcessingException](../../../src/main/java/com/incidentiq/messaging/domain/exception/RetryableEventProcessingException.java) · domain.exception.RetryableEventProcessingException — class RetryableEventProcessingException
- [UnsupportedEventSchemaException](../../../src/main/java/com/incidentiq/messaging/domain/exception/UnsupportedEventSchemaException.java) · domain.exception.UnsupportedEventSchemaException — class UnsupportedEventSchemaException
- [ConsumerReceipt](../../../src/main/java/com/incidentiq/messaging/domain/model/ConsumerReceipt.java) · domain.model.ConsumerReceipt — record ConsumerReceipt
- [EventEnvelope](../../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java) · domain.model.EventEnvelope — withPublishedAt, LogIngestedPayload, IncidentDetectedPayload, IncidentLifecyclePayload, AnalysisRequestedPayload, AnalysisCompletedPayload, AnalysisFailedPayload, KnowledgeIndexingRequestedPayload, KnowledgeIndexingCompletedPayload, KnowledgeIndexingFailedPayload
- [EventId](../../../src/main/java/com/incidentiq/messaging/domain/model/EventId.java) · domain.model.EventId — random, of, fromString, toString
- [EventType](../../../src/main/java/com/incidentiq/messaging/domain/model/EventType.java) · domain.model.EventType — fromString
- [OutboxEvent](../../../src/main/java/com/incidentiq/messaging/domain/model/OutboxEvent.java) · domain.model.OutboxEvent — record OutboxEvent
- [OutboxStatus](../../../src/main/java/com/incidentiq/messaging/domain/model/OutboxStatus.java) · domain.model.OutboxStatus — canTransitionTo
- [ProcessedLogProjection](../../../src/main/java/com/incidentiq/messaging/domain/model/ProcessedLogProjection.java) · domain.model.ProcessedLogProjection — record ProcessedLogProjection
- [BackoffCalculator](../../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java) · domain.service.BackoffCalculator — exponentialWithJitter
- [ErrorMessageSanitizer](../../../src/main/java/com/incidentiq/messaging/domain/service/ErrorMessageSanitizer.java) · domain.service.ErrorMessageSanitizer — sanitize
- [PartitionKeyGenerator](../../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java) · domain.service.PartitionKeyGenerator — forService
- [MessagingConfigAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingConfigAdapter.java) · infrastructure.config.MessagingConfigAdapter — isMessagingEnabled, logsIngestedTopic, logsDeadLetterTopic, incidentsDetectedTopic, incidentsDetectedDeadLetterTopic, incidentsCreatedTopic, incidentsUpdatedTopic, analysisRequestedTopic, analysisRequestedDeadLetterTopic, analysisCompletedTopic
- [MessagingProperties](../../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingProperties.java) · infrastructure.config.MessagingProperties — isEnabled, setEnabled, getMaxEventBytes, setMaxEventBytes, getMaxReplayCount, setMaxReplayCount, getTopics, getProducer, getOutbox, getConsumer
- [MessagingKafkaConfig](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java) · infrastructure.kafka.config.MessagingKafkaConfig — incidentIqProducerFactory, kafkaTemplate, incidentIqConsumerFactory, incidentIqKafkaErrorHandler, incidentIqKafkaListenerContainerFactory
- [KafkaLogIngestedConsumer](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/consumer/KafkaLogIngestedConsumer.java) · infrastructure.kafka.consumer.KafkaLogIngestedConsumer — onMessage
- [KafkaDeadLetterRecoverer](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/error/KafkaDeadLetterRecoverer.java) · infrastructure.kafka.error.KafkaDeadLetterRecoverer — accept
- [DisabledEventPublisherAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/DisabledEventPublisherAdapter.java) · infrastructure.kafka.producer.DisabledEventPublisherAdapter — publish
- [KafkaEventPublisherAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java) · infrastructure.kafka.producer.KafkaEventPublisherAdapter — setTracer, publish
- [JacksonEventEnvelopeCodec](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/serializer/JacksonEventEnvelopeCodec.java) · infrastructure.kafka.serializer.JacksonEventEnvelopeCodec — serialize, serializeWithPublishedAt, deserializeLogIngested, deserializeIncidentDetected, deserializeIncidentLifecycle, deserializeAnalysisRequested, deserializeAnalysisCompleted, deserializeAnalysisFailed, deserializeKnowledgeIndexingRequested, deserializeKnowledgeIndexingCompleted
- [MessagingTopicConfig](../../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/topic/MessagingTopicConfig.java) · infrastructure.kafka.topic.MessagingTopicConfig — logsIngestedTopic, logsDeadLetterTopic, incidentsDetectedTopic, incidentsDetectedDeadLetterTopic, incidentsCreatedTopic, incidentsUpdatedTopic, analysisRequestedTopic, analysisRequestedDeadLetterTopic, analysisCompletedTopic, analysisFailedTopic
- [MicrometerMessagingMetricsAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/MicrometerMessagingMetricsAdapter.java) · infrastructure.metrics.MicrometerMessagingMetricsAdapter — class MicrometerMessagingMetricsAdapter
- [OutboxBacklogHealthIndicator](../../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/OutboxBacklogHealthIndicator.java) · infrastructure.metrics.OutboxBacklogHealthIndicator — health
- [OutboxBackpressureBridge](../../../src/main/java/com/incidentiq/messaging/infrastructure/metrics/OutboxBackpressureBridge.java) · infrastructure.metrics.OutboxBackpressureBridge — class OutboxBackpressureBridge
- [JdbcConsumerReceiptRepositoryAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcConsumerReceiptRepositoryAdapter — recordReceiptIfAbsent, existsByConsumerAndEventId, deleteOlderThanBatch
- [JdbcOutboxRepositoryAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcOutboxRepositoryAdapter — insertIgnoreConflicts, findById, claimPendingBatch, markPublished, scheduleRetry, markFailed, recoverExpiredClaims, prepareFailedForReplay, deletePublishedOlderThanBatch, loadQueueStats
- [JdbcProcessedLogProjectionRepositoryAdapter](../../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcProcessedLogProjectionRepositoryAdapter.java) · infrastructure.persistence.adapter.JdbcProcessedLogProjectionRepositoryAdapter — saveProjection, findRecentByProjectId
- [AdminEventReplayController](../../../src/main/java/com/incidentiq/messaging/infrastructure/replay/AdminEventReplayController.java) · infrastructure.replay.AdminEventReplayController — replayFailedOutboxEvent, ReplayEventRequest, ReplayEventResponse
- [OutboxAndReceiptRetentionService](../../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxAndReceiptRetentionService.java) · infrastructure.scheduler.OutboxAndReceiptRetentionService — scheduledOutboxCleanup, scheduledReceiptCleanup, purgePublishedOutbox, purgeExpiredReceipts
- [OutboxPublisherLifecycle](../../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java) · infrastructure.scheduler.OutboxPublisherLifecycle — pollAndPublish, start, stop, isRunning, getPhase
