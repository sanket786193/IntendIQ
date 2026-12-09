# Architecture Decision Record: Distributed Rate Limiting with Redis Lua Token Bucket

## Status
Accepted (Phase 11)

## Context
In-memory rate limiters enforce quotas per-JVM only, allowing multi-instance horizontal scaling to multiply effective rate limits for authentication, log ingestion, AI investigations, and SSE connections.

## Decision
1. Implement `RedisTokenBucketRateLimiter` using an atomic Redis Lua `HMGET`/`HMSET`/`EXPIRE` Token Bucket script returning `{allowed, remaining, retryAfterSeconds}`.
2. Resolve client IP behind proxies strictly via `TrustedProxyClientIpResolver` (right-to-left traversal skipping only configured `trusted-proxies` CIDRs) to defeat `X-Forwarded-For` header spoofing.
3. Define explicit per-category failure fallback policies when `redis-enabled=true` encounters Redis unavailability:
   - `FAIL_CLOSED` (`ai_investigation`, `knowledge_upload`, `integration_test`) -> HTTP 503 + `Retry-After`
   - `CONSERVATIVE_LOCAL` (`login`, `registration`, `token_refresh`, `log_ingestion`, `rule_simulation`, `sse_connection`) -> half-capacity local token bucket
   - `BOUNDED_LOCAL` (`management_api`) -> local per-instance token bucket
4. Preserve local in-memory delegation seamlessly when `incidentiq.reliability.redis-enabled=false` (dev/non-Docker test environments).
