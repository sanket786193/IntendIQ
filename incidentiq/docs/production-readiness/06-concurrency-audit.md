# 06 — Concurrency, Multithreading & Resource Management Audit

- **Audit Date**: 2026-12-10
- **Methodology**: Inspection of executors, locks, maps, SSE emitter registries, HTTP clients, and optimistic/pessimistic DB locking. Live multi-thread DB integration tests are **`BLOCKED`** locally pending Docker.

---

## Verified Mechanisms

- **Worker Leasing & Fencing**: `OutboxPublishCoordinator`, `InvestigationExecutionService`, `IndexingExecutionService`, and `NotificationDeliveryExecutionService` claim queued rows via `FOR UPDATE SKIP LOCKED` + `claimToken` + `claimed_until` leases, fence updates by `claimToken` or `version`, and reclaim expired leases transactionally.
- **Incident Race Protection**: Ordered two-row lock (`findTwoLockedOrdered`) avoids merge deadlocks; optimistic `version` check returns `409 Conflict` on stale transitions (`IncidentLifecycleService`).
- **In-Memory Bounded Structures**:
  - `RedisCacheAsideAdapter.keyLocks` caps at `MAX_LOCK_STRIPES = 4096`.
  - `RedisTokenBucketRateLimiter.localBuckets` clears cleanly above `MAX_LOCAL_BUCKETS`.
  - `InMemoryAuthRateLimiter.counters` evicts expired windows and enforces bounded size.
  - `SseNotificationBrokerAdapter` bounds connections per project and per user, removes empty project sets in `unregister()`, and drains all emitters on `GracefulShutdownLifecycle`.
- **Thread Shutdown Fix Applied**: Added `DisposableBean.destroy()` (`shutdownNow()`) to `ProviderResilienceGuard` (`incidentiq-llm-call`) and `EmbeddingResilienceGuard` (`incidentiq-embedding-call`), verified via `ResilienceExecutorShutdownTest`.
- **Remaining Limitation**: Concurrency stress tests against real PostgreSQL/Redis/Kafka (latches across duplicate registration, rotation, ingestion, job claims, rate limiting) await Docker Engine startup.
