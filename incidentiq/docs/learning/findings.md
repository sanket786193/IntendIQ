# Static defect register · no application changes

## F1 · publisher rejects downstream topics

High impact for a full demonstration. Compare the broad list in [MessagingConfigAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/config/MessagingConfigAdapter.java) with the second check in [KafkaEventPublisherAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java). With default distinct names the producer admits logs-ingested, logs-dead-letter and incidents-detected. The other configured names cannot pass this adapter. This conclusion concerns this send path only. A direct framework recoverer can use a different path.



[KafkaEventPublisherAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/kafka/producer/KafkaEventPublisherAdapter.java)

```java
Set<String> allowedTopics = Set.of(
properties.getTopics().getLogsIngested(),
properties.getTopics().getLogsDeadLetter(),
properties.getTopics().getIncidentsDetected()
if (!allowedTopics.contains(topic)) {
throw new NonRetryableEventException("DISALLOWED_TOPIC", "Topic is not in allowlist: " + topic);
SendResult<String, String> result = kafkaTemplate.send(record).get(timeoutMs, TimeUnit.MILLISECONDS);
throw new NonRetryableEventException("KAFKA_REJECTED_RECORD", cause.getMessage(), cause);
```



[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java)

```java
if (!config.allowedTopics().contains(event.topic())) {
outboxRepository.markFailed(
if (ex instanceof NonRetryableEventException || nextAttemptCount >= config.outboxMaxAttempts()) {
outboxRepository.markFailed(event.id(), claimToken, nextAttemptCount, sanitizedError)
outboxRepository.scheduleRetry(event.id(), claimToken, nextAttemptCount, nextAttemptAt, sanitizedError)
```

**Reproduce in a test** — Construct the real adapter with default properties and a mocked KafkaTemplate. Submit a valid lifecycle envelope to the configured incidents-created destination. Expect DISALLOWED_TOPIC before any send. Follow with an outbox test asserting FAILED and a separate allowed log control. Repeat with an unknown destination which must stay rejected.

**Consequence** — A committed incident can coexist with missing automatic analysis, historical indexing or notification routing. Independent job polling and manual endpoints need separate tests. Check outbox status before diagnosing the consumer. Retry alone cannot change a policy failure.

**Proposed remediation** — Define a shared explicit publishing policy with intentionally distinct recovery permissions. Add parameterized tests per supported event and an integration test across the real producer, broker, receipt and downstream row. Review failed rows before selective replay. No fix or runtime reproduction performed in this learning task.

## R2 · offset timing requires a failure test

[KafkaIncidentCreatedAnalysisConsumer](../../src/main/java/com/incidentiq/analysis/infrastructure/kafka/consumer/KafkaIncidentCreatedAnalysisConsumer.java), [KafkaHistoricalIncidentConsumer](../../src/main/java/com/incidentiq/rag/infrastructure/kafka/consumer/KafkaHistoricalIncidentConsumer.java) and [KafkaNotificationConsumer](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java) invoke acknowledgment within transactional listener methods. Their listener factories configure MANUAL_IMMEDIATE. On the consumer thread an offset can advance before the method returns to the JDBC transaction interceptor. A failure during final commit could leave a committed offset and no corresponding work. The actual outcome depends on the effective container transaction and acknowledgment settings. This is a static risk, not an observed lost record.

Test by forcing a database failure at commit time after the acknowledgment call in an isolated group. Inspect committed offset, durable receipt and business row, then restart the listener. Contrast KafkaDetectionLogConsumer calling a transactional service that returns before acknowledgment. If confirmed, move database work behind a separately proxied service and acknowledge only after it returns, preserving replay protection.
