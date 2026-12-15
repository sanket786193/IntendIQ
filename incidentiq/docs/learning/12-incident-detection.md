# 12 incident detection

[Contents](README.md) · [13 incident lifecycle](13-incident-lifecycle.md) →

## Replay a minute

Use an illustrative error-count threshold of three, 60 seconds, one applicable rule and one grouping fingerprint. Keep processing time close to these event times. Assume no prior episode, no cooldown and three distinct source IDs.

|Arrival|Event seconds|Window end|Eligible errors|Interpretation|
|---|---|---|---|---|
|A|100|100|1|First observation|
|B|140|140|2|Same group|
|C|120|140|3|Late but in range, threshold reached|
|C replay|120|140|3|Same Kafka identity stops at receipt|
|D|160|160|3|100 drops at the open left edge, active episode can collect evidence|

[DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java).process uses now minus rule window minus allowed lateness as an admission cutoff (base lateness 2m). The group end is the later of previous observation time and event time. Admitted does not imply counted. A sample at 95 arriving at processing time 160 may pass admission yet fall outside (100,160]. This is event-time grouping with a processing-time guard.



[DetectionEngineService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionEngineService.java)

```java
boolean claimed = receiptRepository.recordReceiptIfAbsent(new ConsumerReceipt(
.sorted(Comparator.comparing(DetectionRule::id)) // deterministic lock ordering
Instant latenessCutoff = now.minusSeconds(rule.windowSeconds()).minus(allowedLateness);
if (event.occurredAt().isBefore(latenessCutoff)) {
ClassifiedObservation classified = ObservationClassifier.classify(rule, event);
DetectionState state = stateRepository.lockOrCreate(
Instant windowEnd = (state.lastObservationAt() != null && state.lastObservationAt().isAfter(event.occurredAt()))
Instant windowStart = SlidingWindowAggregator.windowStart(windowEnd, rule.windowSeconds());
state.environment(), state.groupingFingerprint(), state.activeEpisodeId(), state.currentState(),
now, windowEnd, state.lastEmittedAt(), state.recoveryCandidateSince(), state.version()
rule.id(), rule.revision(), groupKey, windowStart, windowEnd, config.maxEvidencePerCandidate()
state.environment(), state.groupingFingerprint(), state.activeEpisodeId(), state.currentState(),
now, windowEnd, state.lastEmittedAt(),
if (state.currentState() == DetectionStateStatus.ACTIVE && state.activeEpisodeId() != null) {
DetectionCandidate active = candidateRepository.findActiveByEpisodeId(state.activeEpisodeId())
window.windowStart(),
window.windowEnd(),
windowEnd
state.environment(), state.groupingFingerprint(), state.activeEpisodeId(),
DetectionStateStatus.ACTIVE, now, windowEnd, state.lastEmittedAt(), null, state.version()
window.windowStart(),
window.windowEnd(),
windowEnd,
boolean inCooldown = state.isInCooldown(now, rule.cooldownSeconds());
if (inCooldown) {
```



[JdbcDetectionObservationRepositoryAdapter](../../src/main/java/com/incidentiq/detection/infrastructure/persistence/adapter/JdbcDetectionObservationRepositoryAdapter.java)

```java
AND occurred_at > ?
AND occurred_at <= ?
AND occurred_at > ?
AND occurred_at <= ?
ORDER BY occurred_at DESC
AND occurred_at > ?
AND occurred_at <= ?
WHERE occurred_at < ?
ORDER BY occurred_at ASC
```


Use ObservationClassifier to distinguish ignored, heartbeat and eligible samples. ErrorCountStrategy counts matches. ErrorRateStrategy divides eligible failures by total samples after the minimum. LatencyThresholdStrategy and CriticalEventStrategy are separate deterministic rules. SeverityClassifier considers configured escalation. The production path queries persistent observations. The in-memory window helper illustrates interval semantics without implying the service stores every sample in a Java tree.

State locking serializes decisions within a rule revision and group. Existing active episodes receive updates. Cooldown can suppress publication even if a candidate exists. Evidence is capped. DetectionRecoveryService requires sufficient healthy observation over the recovery duration. No traffic alone is weak evidence. A new event ID with the same episode is a separate idempotency case in AutomaticIncidentCreationService.


[DetectionRecoveryService](../../src/main/java/com/incidentiq/detection/application/usecase/DetectionRecoveryService.java)

```java
boolean healthyAndObserved = isMeasuredHealthy(rule, state, window, windowStart, now);
if (!healthyAndObserved) {
long sustainedSeconds = Duration.between(candidateSince, now).getSeconds();
if (sustainedSeconds < rule.recoveryConfig().recoveryDurationSeconds()) {
int minSamples = rule.recoveryConfig().minimumRecoverySamples();
if (window.totalSamples() < minSamples || window.totalSamples() == 0) {
if (window.totalSamples() < minSamples) {
boolean hasTraffic = observationRepository.hasRecentServiceActivity(
if (!hasTraffic) {
```
