# 10 transactional outbox

[Contents](README.md) · [11 algorithms and dsa](11-algorithms-and-dsa.md) →

Writing PostgreSQL first risks a committed log with a lost message. Publishing first risks a message for a rolled-back log. The outbox stores the fact and intent together, then pays polling latency and replay complexity to avoid either split at acceptance.



[JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java)

```java
WHERE status = 'PENDING'
AND next_attempt_at <= ?
FOR UPDATE SKIP LOCKED
SET status = 'PROCESSING',
claim_token = ?,
SET status = 'PUBLISHED',
claim_token = NULL,
AND status = 'PROCESSING'
AND claim_token = ?
SET status = 'PENDING',
claim_token = NULL,
AND status = 'PROCESSING'
AND claim_token = ?
SET status = 'FAILED',
claim_token = NULL,
AND status = 'PROCESSING'
AND claim_token = ?
WHERE status = 'PROCESSING'
AND claimed_until < ?
FOR UPDATE SKIP LOCKED
SET status = CASE WHEN o.attempt_count + 1 >= ? THEN 'FAILED' ELSE 'PENDING' END,
claim_token = NULL,
SET status = 'PENDING',
claim_token = NULL,
AND status = 'FAILED'
WHERE status = 'PUBLISHED'
String status = rs.getString("status");
```



[OutboxPublishCoordinator](../../src/main/java/com/incidentiq/messaging/application/usecase/OutboxPublishCoordinator.java)

```java
public int recoverExpiredClaims() {
Integer recovered = transactionTemplate.execute(status ->
outboxRepository.recoverExpiredClaims(
UUID claimToken = UUID.randomUUID();
List<OutboxEvent> claimed = transactionTemplate.execute(status ->
claimToken,
futures.add(CompletableFuture.runAsync(() -> publishSingleEvent(event, claimToken), executor));
CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
void publishSingleEvent(OutboxEvent event, UUID claimToken) {
claimToken,
Boolean updated = transactionTemplate.execute(status ->
outboxRepository.markPublished(event.id(), claimToken, Instant.now(clock))
log.warn("Outbox event {} claimToken={} was fenced before marking PUBLISHED", event.id(), claimToken);
handlePublishFailure(event, claimToken, ex);
private void handlePublishFailure(OutboxEvent event, UUID claimToken, RuntimeException ex) {
Boolean updated = transactionTemplate.execute(status ->
outboxRepository.markFailed(event.id(), claimToken, nextAttemptCount, sanitizedError)
log.warn("Stale claim {} could not mark event {} FAILED", claimToken, event.id());
Boolean rescheduled = transactionTemplate.execute(status ->
outboxRepository.scheduleRetry(event.id(), claimToken, nextAttemptCount, nextAttemptAt, sanitizedError)
log.warn("Stale claim {} could not reschedule retry for event {}", claimToken, event.id());
```

### Success

```mermaid
sequenceDiagram
    API->>DB: Commit log and PENDING together
    Poller->>DB: Claim token and lease then commit
    Poller->>Kafka: Send allowed record
    Kafka-->>Poller: Ack
    Poller->>DB: Mark PUBLISHED if token matches
```

### Kafka outage

```mermaid
sequenceDiagram
    Poller->>DB: Claim due row
    Poller->>Kafka: Send
    Kafka--xPoller: Timeout or failure
    Poller->>DB: Schedule retry or mark FAILED at cap
```

### Crash before publication

```mermaid
sequenceDiagram
    API->>DB: Commit intent
    A->>DB: Claim then crash
    B->>DB: Recover expired lease
    B->>DB: Claim due work if attempts remain
    B->>Kafka: Send
```

### Crash after publication

```mermaid
sequenceDiagram
    A->>Kafka: Send E
    Kafka-->>A: Ack
    Note over A: Crash before status update
    B->>DB: Recover and reclaim
    B->>Kafka: Send same E again
```

### Duplicate delivery

```mermaid
sequenceDiagram
    Kafka->>Detection: E
    Detection->>DB: Commit receipt and rule effect
    Kafka->>Detection: E again
    Detection->>DB: Receipt conflict
    Detection-->>Kafka: Ack without another effect
```


Check FAILED separately from PENDING. Retryable failures use capped exponential backoff with jitter. Nonretryable policy errors stop early. A stale update affecting zero rows must never be treated as new ownership. [EventReplayService](../../src/main/java/com/incidentiq/messaging/application/usecase/EventReplayService.java) is a separate administrative path. Inspect receipt retention before old replays. A failed row, a DLT record and an uncommitted consumer offset call for different recovery procedures.
