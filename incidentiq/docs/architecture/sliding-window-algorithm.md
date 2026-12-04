# Exact Sliding Window Algorithm & Event-Time Semantics

## 1. Exact Half-Open Window Semantics `(windowEnd - duration, windowEnd]`

`JdbcDetectionObservationRepositoryAdapter` and `SlidingWindowAggregator.BoundedWindowBuffer` (simulation) both evaluate exact PostgreSQL timestamps over `(windowEnd - windowSeconds, windowEnd]`:
- Observation `occurred_at = windowEnd - windowSeconds` is excluded; `occurred_at = windowEnd` is included.
- Primary key `(rule_id, rule_revision, grouping_fingerprint, dedup_key)` deduplicates per `log:<logId>` or `req:<requestId>` so repeated log lines for one HTTP request or redelivered Kafka messages never inflate window counts.

## 2. Complexity Analysis

- **Observation Insert**: `O(log N)` B-tree primary-key check + insert (`N` = active observations within retention `2h`).
- **Window Aggregation Query**: `O(log N + k)` index range scan on `idx_detection_obs_window_lookup (rule_id, rule_revision, grouping_fingerprint, occurred_at DESC)` where `k` = observations inside the window.
- **Simulation In-Memory Buffer**: `O(log k + k)` per event using `TreeMap<Instant, List<WindowObservation>>` + `HashSet` eviction.
- **Space Bounding**: `DetectionObservationRetentionService` deletes observations older than `observation-retention` (`2h`) in bounded 1,000-row batches; `maxActiveGroupsPerRule` (`1000`) bounds distinct grouping keys per rule.

## 3. Event-Time Lateness Policy

- Each service's monotonic window `windowEnd = max(state.lastObservationAt, event.occurredAt)` is isolated per `(projectId, serviceId, environment)` so one service's clock skew cannot distort another.
- Events older than `now - windowSeconds - allowedLateness` (`2m` default) are recorded under `incidentiq.detection.events.late` and excluded from live threshold evaluation.
