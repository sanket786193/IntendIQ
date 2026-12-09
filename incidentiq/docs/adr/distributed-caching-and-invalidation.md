# Architecture Decision Record: Distributed Caching & Post-Commit Invalidation

## Status
Accepted (Phase 11)

## Context
Repeated reads of project metadata, monitored service definitions, active detection rule snapshots, dashboard overviews, and incident statistics create avoidable PostgreSQL query load under concurrent dashboard traffic, while stale multi-instance in-memory caches would diverge across replicas.

## Decision
1. Introduce `DistributedCachePort` (`com.incidentiq.reliability.application.port`) backed by `RedisCacheAsideAdapter` (Redis 7.4 `StringRedisTemplate` + Jackson 3 JSON + jittered TTLs + local single-flight stampede locks).
2. PostgreSQL remains strictly authoritative.
3. Cache authorization BEFORE lookup: `projectAccessPort.requireAccess(...)` always runs prior to consulting `DistributedCachePort`; project metadata strips user-specific roles from cached payloads, and dashboard overviews scope keys by `(projectId, actingUserId, range)`.
4. Post-commit invalidation (`PostCommitCacheInvalidation.afterCommit`) runs only after PostgreSQL transactions commit so uncommitted writes or rolled-back transactions never poison caches.
5. Secrets, JWTs, refresh tokens, API keys, integration credentials, and raw log queries are never cached.

## Consequences
- Zero data loss on Redis failure; seamless fallback to PostgreSQL loads with Micrometer telemetry (`incidentiq.cache.operations`).
