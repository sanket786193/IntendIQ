# 09 kafka mastery

[Contents](README.md) · [10 transactional outbox](10-transactional-outbox.md) →

A broker stores records in topic partitions. A group shares those partitions among consumers. An offset is a position inside one partition. Rebalancing transfers ownership and may expose uncommitted work again. A group can be current while another falls behind.

## Configured names and bindings

[application.yml](../../src/main/resources/application.yml) defaults, including recovery destinations. Environment overrides can change these names. The analysis execution listener adds -worker to the main AI group.

```yaml
      logs-ingested: ${KAFKA_TOPIC_LOGS_INGESTED:incidentiq.logs.ingested.v1}
      logs-dead-letter: ${KAFKA_TOPIC_LOGS_DLT:incidentiq.logs.ingested.v1.DLT}
      incidents-detected: ${KAFKA_TOPIC_INCIDENTS_DETECTED:incidentiq.incidents.detected.v1}
      incidents-detected-dead-letter: ${KAFKA_TOPIC_INCIDENTS_DETECTED_DLT:incidentiq.incidents.detected.v1.DLT}
      incidents-created: ${KAFKA_TOPIC_INCIDENTS_CREATED:incidentiq.incidents.created.v1}
      incidents-updated: ${KAFKA_TOPIC_INCIDENTS_UPDATED:incidentiq.incidents.updated.v1}
      analysis-requested: ${KAFKA_TOPIC_ANALYSIS_REQUESTED:incidentiq.analysis.requested.v1}
      analysis-requested-dead-letter: ${KAFKA_TOPIC_ANALYSIS_REQUESTED_DLT:incidentiq.analysis.requested.v1.DLT}
      analysis-completed: ${KAFKA_TOPIC_ANALYSIS_COMPLETED:incidentiq.analysis.completed.v1}
      analysis-failed: ${KAFKA_TOPIC_ANALYSIS_FAILED:incidentiq.analysis.failed.v1}
      knowledge-indexing-requested: ${KAFKA_TOPIC_KNOWLEDGE_INDEXING_REQUESTED:incidentiq.knowledge.indexing.requested.v1}
      knowledge-indexing-requested-dead-letter: ${KAFKA_TOPIC_KNOWLEDGE_INDEXING_REQUESTED_DLT:incidentiq.knowledge.indexing.requested.v1.DLT}
      knowledge-indexing-completed: ${KAFKA_TOPIC_KNOWLEDGE_INDEXING_COMPLETED:incidentiq.knowledge.indexing.completed.v1}
      knowledge-indexing-failed: ${KAFKA_TOPIC_KNOWLEDGE_INDEXING_FAILED:incidentiq.knowledge.indexing.failed.v1}
      knowledge-deleted: ${KAFKA_TOPIC_KNOWLEDGE_DELETED:incidentiq.knowledge.deleted.v1}
      notifications-requested: ${KAFKA_TOPIC_NOTIFICATIONS_REQUESTED:incidentiq.notifications.requested.v1}
      notifications-requested-dead-letter: ${KAFKA_TOPIC_NOTIFICATIONS_REQUESTED_DLT:incidentiq.notifications.requested.v1.DLT}
      notifications-completed: ${KAFKA_TOPIC_NOTIFICATIONS_COMPLETED:incidentiq.notifications.completed.v1}
      notifications-failed: ${KAFKA_TOPIC_NOTIFICATIONS_FAILED:incidentiq.notifications.failed.v1}
      partitions: ${MESSAGING_TOPICS_PARTITIONS:3}
      replication-factor: ${MESSAGING_TOPICS_REPLICATION_FACTOR:1}
      acks: all
      group-id: ${KAFKA_CONSUMER_GROUP_ID:incidentiq-log-processing-v1}
      group-id: ${DETECTION_CONSUMER_GROUP_ID:incidentiq-incident-detection-v1}
      group-id: ${INCIDENT_CONSUMER_GROUP_ID:incidentiq-incident-management-v1}
      group-id: ${INCIDENTIQ_AI_CONSUMER_GROUP_ID:incidentiq-ai-analysis-v1}
      indexing-group-id: ${INCIDENTIQ_RAG_INDEXING_CONSUMER_GROUP:incidentiq-knowledge-indexing-v1}
      historical-group-id: ${INCIDENTIQ_RAG_HISTORICAL_CONSUMER_GROUP:incidentiq-historical-knowledge-v1}
      group-id: ${INCIDENTIQ_NOTIFICATION_CONSUMER_GROUP:incidentiq-notification-events-v1}
```



[KafkaAnalysisRequestedConsumer](../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/consumer/KafkaAnalysisRequestedConsumer.java)

```java
topics = "${incidentiq.messaging.topics.analysis-requested}",
groupId = "${incidentiq.ai.consumer.group-id}-worker",
acknowledgment.acknowledge();
workerExecutor.execute(() -> executeUseCase.executeJobById(p.jobId(), "kafka-worker-" + p.jobId()));
acknowledgment.acknowledge();
```



[KafkaIncidentCreatedAnalysisConsumer](../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/consumer/KafkaIncidentCreatedAnalysisConsumer.java)

```java
topics = "${incidentiq.messaging.topics.incidents-created}",
groupId = "${incidentiq.ai.consumer.group-id}",
@Transactional
acknowledgment.acknowledge();
acknowledgment.acknowledge();
```



[KafkaDetectionLogConsumer](../../src/main/java/com/incidentiq/detection/infrastructure/kafka/consumer/KafkaDetectionLogConsumer.java)

```java
topics = "${incidentiq.messaging.topics.logs-ingested}",
groupId = "${incidentiq.detection.consumer.group-id}",
acknowledgment.acknowledge();
```



[KafkaIncidentDetectedConsumer](../../src/main/java/com/incidentiq/incident/infrastructure/kafka/consumer/KafkaIncidentDetectedConsumer.java)

```java
topics = "${incidentiq.messaging.topics.incidents-detected}",
groupId = "${incidentiq.incident.consumer.group-id}",
acknowledgment.acknowledge();
```



[KafkaLogIngestedConsumer](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/consumer/KafkaLogIngestedConsumer.java)

```java
topics = "${incidentiq.messaging.topics.logs-ingested}",
groupId = "${incidentiq.messaging.consumer.group-id}",
acknowledgment.acknowledge();
```



[KafkaNotificationConsumer](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java)

```java
topics = {
"${incidentiq.messaging.topics.incidents-created}",
"${incidentiq.messaging.topics.incidents-updated}",
"${incidentiq.messaging.topics.analysis-completed}",
"${incidentiq.messaging.topics.analysis-failed}",
"${incidentiq.messaging.topics.knowledge-indexing-completed}",
"${incidentiq.messaging.topics.knowledge-indexing-failed}"
groupId = "${incidentiq.notification.consumer.group-id}",
@Transactional
acknowledgment.acknowledge();
acknowledgment.acknowledge();
```



[KafkaHistoricalIncidentConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java)

```java
topics = "${incidentiq.messaging.topics.incidents-updated}",
groupId = "${incidentiq.rag.consumer.historical-group-id}",
@Transactional
acknowledgment.acknowledge();
acknowledgment.acknowledge();
acknowledgment.acknowledge();
```



[KafkaKnowledgeIndexingConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaKnowledgeIndexingConsumer.java)

```java
topics = "${incidentiq.messaging.topics.knowledge-indexing-requested}",
groupId = "${incidentiq.rag.consumer.indexing-group-id}",
acknowledgment.acknowledge();
workerExecutor.execute(() -> executeUseCase.executeJobById(
acknowledgment.acknowledge();
```


## Publisher → payload → interested reader

Follow [OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java) for the serialized command. Each business row below uses the outbox path. Publication is a separate transaction from consumer effects. Default allowlisting blocks later lifecycle sends as described in [F1](findings.md).

|Origin and destination suffix|Payload and work|Scope key and receiver|
|---|---|---|
|Ingestion · logs.ingested|Log ID, source ID, level, message, timing and HTTP hints|Project/service → projection and detection groups|
|Detection · incidents.detected|Candidate, episode, rule snapshot and evidence|Project/service → incident management|
|Incident · incidents.created and incidents.updated|Lifecycle status and incident identity|Project/service → creation analysis or historical knowledge respectively, plus notifications|
|Analysis · analysis.requested|Investigation and job references|Project/service → AI worker group|
|Analysis · analysis.completed and analysis.failed|Result or failure metadata|Project/service → notifications|
|RAG · knowledge.indexing.requested|Version and job identity|Project/effective service → indexing worker|
|RAG · knowledge.indexing.completed and failed|Indexing result or failure|Project/effective service → notifications|
|RAG · knowledge.deleted|Document deletion|Project/effective service → no direct annotated subscriber identified|
|Notification · notifications.requested, completed and failed|Delivery, channel and status|Project/global service sentinel → no direct annotated subscriber identified|

The global sentinel is a zero UUID. [KafkaDeadLetterRecoverer](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/error/KafkaDeadLetterRecoverer.java) directly uses KafkaTemplate. It special-cases incidents-detected, analysis-requested and knowledge-indexing-requested and falls back to the log DLT otherwise. A configured notifications-requested DLT does not establish a matching branch. See [R2](findings.md) for offset timing. Inspect each factory for actual routing before assuming a corresponding replay consumer. Compare these payload declarations.

```java
public record LogIngestedPayload( UUID logId, String sourceEventId, String level, String message, String exceptionType, String loggerName, String topStackFrame, String eventCategory, String requestId, Integer httpStatus, Long durationMs, Instant occurredAt )

public record IncidentDetectedPayload( UUID candidateId, UUID episodeId, UUID ruleId, int ruleRevision, String fingerprint, String severity, String ruleType, double observedValue, double threshold, int windowSeconds, List<UUID> evidenceLogIds )

public record IncidentLifecyclePayload( UUID incidentId, String reference, String severity, String previousSeverity, String status, String previousStatus, String source, UUID assignedTo, UUID previousAssignedTo, UUID detectionCandidateId, UUID detectionEpisodeId, UUID targetIncidentId, Integer reopenCount, String reason, long version )

public record AnalysisRequestedPayload( UUID jobId, UUID incidentId, String triggerType, String investigationType, String provider, String modelName, String promptVersion )

public record AnalysisCompletedPayload( UUID analysisId, UUID incidentId, UUID jobId, String status, String analysisStatus, int hypothesisCount, String provider, String modelName )

public record AnalysisFailedPayload( UUID jobId, UUID incidentId, String failureCode, int attemptCount, String provider, String modelName )

public record KnowledgeIndexingRequestedPayload( UUID documentId, UUID documentVersionId, UUID indexingJobId, int revision, String documentType, String sourceType )

public record KnowledgeIndexingCompletedPayload( UUID documentId, UUID documentVersionId, UUID indexingJobId, int revision, int totalChunks, String embeddingModelKey )

public record KnowledgeIndexingFailedPayload( UUID documentId, UUID documentVersionId, UUID indexingJobId, int revision, String failureCode )

public record KnowledgeDocumentDeletedPayload( UUID documentId, UUID deletedBy, String reason )

public record NotificationEventPayload( UUID deliveryId, UUID notificationId, String channelType, String sourceEventType, UUID sourceEventId, String status, String failureCode )
```

Ack before work risks loss (at most once). Commit then ack permits repeats (at least once). Kafka transactions alone cannot make an external HTTP effect or PostgreSQL commit atomic. Here distinguish the explicit detection service transaction from listeners that acknowledge inside their own transactional method, and from executor dispatch which can precede job completion.

### Why keep Kafka in a monolith?

[OutboxEnqueueService](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxEnqueueService.java) · Independent groups can consume a durable log at different speeds. Detection and projection need different local effects for the same ingestion.

**Try it** — When would a database queue suffice? Write a counterexample before reading the answer key.

### What is the routing unit?

[PartitionKeyGenerator](../../src/main/java/com/incidentiq/messaging/domain/service/PartitionKeyGenerator.java) · The service key is derived from project and service IDs. The producer sends it with the serialized envelope.

**Try it** — What if one service dominates? Write a counterexample before reading the answer key.

### What does a partition represent?

[MessagingTopicConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/topic/MessagingTopicConfig.java) · It is one ordered broker log within a topic. Configured partition count bounds useful group parallelism.

**Try it** — How many active readers for three partitions and five consumers? Write a counterexample before reading the answer key.

### Why acks all?

[MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java) · The producer waits for in-sync replication acknowledgment. With replication factor one only the leader may hold data.

**Try it** — Does idempotent production prevent outbox replay? Write a counterexample before reading the answer key.

### When is a log acknowledged?

[KafkaDetectionLogConsumer](../../src/main/java/com/incidentiq/detection/infrastructure/kafka/consumer/KafkaDetectionLogConsumer.java) · Processing returns before acknowledgment in this listener. A committed database effect can precede offset advancement.

**Try it** — What if rebalancing happens between them? Write a counterexample before reading the answer key.

### What travels outside the payload?

[EventEnvelope](../../src/main/java/com/incidentiq/messaging/domain/model/EventEnvelope.java) · An envelope carries event identity, version and scope. The log consumer validates type and version before typed processing.

**Try it** — How do you evolve a schema? Write a counterexample before reading the answer key.

### Why have a projection consumer?

[EventProcessingService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventProcessingService.java) · It creates a separate processed view of an event. Its receipt identity must be independent from detection.

**Try it** — Could one global receipt work? Write a counterexample before reading the answer key.

### What if PostgreSQL commits while Kafka is down?

[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java) · Pending intent survives the request. Retryable failures are rescheduled until the attempt limit.

**Try it** — Does processing resume indefinitely? Write a counterexample before reading the answer key.

### Why might an incident event never reach Kafka?

[KafkaEventPublisherAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java) · The adapter has a narrower topic allowlist than configuration. An incident-created topic fails before the send call with default names.

**Try it** — Will more broker capacity fix it? Write a counterexample before reading the answer key.

### What does the claim token protect?

[JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java) · A conditional update checks current ownership. An old worker cannot mark a newly claimed row with its stale token.

**Try it** — Can fencing undo an accepted publish? Write a counterexample before reading the answer key.

### When should operators replay?

[EventReplayService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java) · After diagnosing and addressing the failed event cause. Replay changes what consumers may see and must be authorized.

**Try it** — What should you compare after replay? Write a counterexample before reading the answer key.

### Why use a dead-letter path?

[MessagingKafkaConfig](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/config/MessagingKafkaConfig.java) · Repeatedly bad records can obstruct healthy traffic. The listener error handler distinguishes retry behavior and recovery.

**Try it** — How do you verify dead-letter handling? Write a counterexample before reading the answer key.

### What converts detection into response work?

[KafkaIncidentDetectedConsumer](../../src/main/java/com/incidentiq/incident/infrastructure/kafka/consumer/KafkaIncidentDetectedConsumer.java) · An incident listener interprets the detected event. Automatic creation validates service scope and checks the primary episode.

**Try it** — Can two distinct event IDs refer to one episode? Write a counterexample before reading the answer key.

### Why listen to several lifecycle topics?

[KafkaNotificationConsumer](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java) · One routing path handles incident, analysis and knowledge outcomes. Order across these topics is independent.

**Try it** — How do you handle a delayed completion? Write a counterexample before reading the answer key.

### Which updates matter to historical retrieval?

[KafkaHistoricalIncidentConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java) · The listener selects resolution, reopening and merge events. An old resolution can become misleading after reopening.

**Try it** — How do you test history freshness? Write a counterexample before reading the answer key.
