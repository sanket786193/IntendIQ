# 17 concurrency mastery

[Contents](README.md) · [18 reliability mastery](18-reliability-mastery.md) →

A thread executes instructions. A pool reuses or bounds workers. Atomicity means a check and change have one observable outcome. Visibility means a second worker can see the change. A concurrent map protects map operations but a mutable value still needs coordination. RedisTokenBucketRateLimiter synchronizes on a local bucket. A database row lock coordinates replicas. A lease expires, so a paused owner needs an additional ownership check.

## Rehearse a race

A claims J with token T1 and version 4. Its provider stalls. After expiry B recovers and claims J under T2. A wakes. Its guarded write must affect zero rows. A random token here is an ownership equality check, not a monotonically ordered fencing number accepted by an external provider. Test both result rows and externally observable duplicates.



[JdbcOutboxRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcOutboxRepositoryAdapter.java)

```java
FOR UPDATE SKIP LOCKED
AND claim_token = ?
AND claim_token = ?
AND claim_token = ?
AND claimed_until < ?
FOR UPDATE SKIP LOCKED
```



[JdbcInvestigationRepositoryAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/persistence/adapter/JdbcInvestigationRepositoryAdapter.java)

```java
FOR UPDATE SKIP LOCKED
AND claimed_until < ?
FOR UPDATE SKIP LOCKED
public boolean updateJobWithLeaseCheck(InvestigationJob j, UUID expectedClaimToken, long expectedVersion) {
AND claim_token = ?
AND version = ?
j.getId(), j.getProjectId(), expectedClaimToken, expectedVersion
public boolean updateJobWithExpectedVersion(InvestigationJob j, long expectedVersion) {
AND version = ?
j.getId(), j.getProjectId(), expectedVersion
```



[JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

```java
public boolean updateDocumentWithExpectedVersion(KnowledgeDocument d, long expectedVersion) {
WHERE id = ? AND project_id = ? AND version = ?
d.getId(), d.getProjectId(), expectedVersion
FOR UPDATE SKIP LOCKED
FOR UPDATE SKIP LOCKED
WHERE status = 'RUNNING' AND claimed_until < ?
FOR UPDATE SKIP LOCKED
public boolean updateJobWithLeaseCheck(IndexingJob j, UUID expectedClaimToken, long expectedVersion) {
WHERE id = ? AND project_id = ? AND claim_token = ? AND version = ?
ts(j.getCompletedAt()), j.getId(), j.getProjectId(), expectedClaimToken, expectedVersion
public boolean updateJobWithExpectedVersion(IndexingJob j, long expectedVersion) {
WHERE id = ? AND project_id = ? AND version = ?
```



[JdbcNotificationRepositoryAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java)

```java
public boolean updateIntegrationWithExpectedVersion(ProjectNotificationIntegration i, long expectedVersion) {
WHERE id = :id AND project_id = :projectId AND version = :expectedVersion
.addValue("expectedVersion", expectedVersion)
FOR UPDATE SKIP LOCKED
WHERE status = 'PROCESSING' AND claimed_until < :now
FOR UPDATE SKIP LOCKED
public boolean updateDeliveryWithLeaseCheck(NotificationDelivery d, UUID expectedToken, long expectedVersion) {
WHERE id = :id AND claim_token = :expectedToken AND version = :expectedVersion
.addValue("expectedToken", expectedToken)
.addValue("expectedVersion", expectedVersion)
public boolean updateDeliveryWithExpectedVersion(NotificationDelivery d, long expectedVersion) {
WHERE id = :id AND version = :expectedVersion
```


Kafka consumers serialize assignments per partition within a group, while database state can still be shared across partitions. Detection sorts rule IDs to reduce lock inversion. Incident updates compare versions. Avoid calling providers while holding row locks. Monitor starvation when all threads wait for connections or futures queued behind themselves.

## Scheduler inventory


[BoundedInvestigationWorkerScheduler](../../src/main/java/com/incidentiq/analysis/infrastructure/scheduler/BoundedInvestigationWorkerScheduler.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.ai.jobs.poll-interval:1s}")
public void pollAndRecover() {
```



[DetectionObservationRetentionService](../../src/main/java/com/incidentiq/detection/infrastructure/scheduler/DetectionObservationRetentionService.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.detection.retention.cleanup-fixed-delay:PT15M}")
public void scheduledCleanup() {
```



[DetectionRecoveryScheduler](../../src/main/java/com/incidentiq/detection/infrastructure/scheduler/DetectionRecoveryScheduler.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.detection.recovery.evaluation-interval:30s}")
public void evaluateRecoveries() {
```



[LogRetentionScheduler](../../src/main/java/com/incidentiq/ingestion/infrastructure/retention/LogRetentionScheduler.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.ingestion.retention.fixed-delay:PT1H}")
public void runCleanup() {
```



[OutboxAndReceiptRetentionService](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxAndReceiptRetentionService.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.messaging.outbox.cleanup-fixed-delay:PT1H}")
public void scheduledOutboxCleanup() {
@Scheduled(fixedDelayString = "${incidentiq.messaging.consumer.receipt-cleanup-fixed-delay:PT6H}")
public void scheduledReceiptCleanup() {
```



[OutboxPublisherLifecycle](../../src/main/java/com/incidentiq/messaging/infrastructure/scheduler/OutboxPublisherLifecycle.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.messaging.outbox.poll-interval:1s}")
public void pollAndPublish() {
public void start() {
public void stop() {
```



[BoundedNotificationDeliveryScheduler](../../src/main/java/com/incidentiq/notification/infrastructure/kafka/BoundedNotificationDeliveryScheduler.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.notification.delivery.poll-interval:2s}")
public void pollDeliveries() {
@Scheduled(fixedDelayString = "${incidentiq.notification.delivery.lease-duration:60s}")
public void recoverExpiredLeases() {
```



[SseNotificationBrokerAdapter](../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseNotificationBrokerAdapter.java)

```java
public void configureShutdownHook(GracefulShutdownLifecycle shutdownLifecycle) {
public void configureCrossInstanceBus(
public void publishProjectEvent(UUID projectId, RealtimeStreamEvent event) {
public void closeAllConnections() {
@Scheduled(fixedDelayString = "${incidentiq.sse.heartbeat-interval:20s}")
public void sendHeartbeatsAndRevalidateMemberships() {
```



[BoundedIndexingWorkerScheduler](../../src/main/java/com/incidentiq/rag/infrastructure/scheduler/BoundedIndexingWorkerScheduler.java)

```java
@Scheduled(fixedDelayString = "${incidentiq.rag.indexing.poll-interval:2s}")
public void pollAndRecover() {
```


Exercise — start two workers with a barrier, claim a single row and assert one winner. Advance a controllable clock beyond the lease, reclaim and attempt completion with both tokens. Repeat with a provider acknowledgment before cancellation.
