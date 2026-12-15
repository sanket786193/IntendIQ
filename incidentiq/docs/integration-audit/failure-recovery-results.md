# Failure & Fault-Injection Recovery Verification

- **Verification Date**: 2026-12-15 (Commit `480e536`)
- **Execution Mode**: Unit & Spring MockMvc fault-injection verified offline; multi-container infrastructure fault injection (PostgreSQL, Kafka broker, Redis, SMTP outages) `BLOCKED` by offline Docker Desktop.

---

## 1. Fault Scenarios Evaluated

| Scenario | Implementation Mechanism | Verified Evidence | Live Container Status |
|---|---|---|---|
| **Transient Provider / SMTP / Webhook Failures & Circuit Breakers** | `ProviderResilienceGuard`, `EmbeddingResilienceGuard`, `EmailNotificationChannelAdapter`, `WebhookNotificationChannelAdapter` enforce bounded timeouts (`60s` LLM/Embedding, `5s` SMTP/Webhook), retryable vs permanent error classification, and Resilience4j circuit breakers (`OPEN` fast-fail). | `ResilienceCircuitBreakerBackpressureTest`, `AnalysisUseCasesAndEvaluationTest` (`RETRYABLE_FAILURE`, `TIMEOUT`, `PERMANENT_FAILURE`, `MALFORMED_JSON`, `INVALID_EVIDENCE_REF`), `RagUseCasesAndEvaluationTest` | `BLOCKED` (live Ollama/OpenAI/SMTP unreachable offline) |
| **Worker Lease Crash Recovery** | `OutboxPublishCoordinator.recoverExpiredClaims`, `InvestigationExecutionService`, `IndexingExecutionService`, `NotificationDeliveryExecutionService` fence state updates with per-claim UUID `claimToken` + `claimedUntil` expiration leases. | `OutboxPublisherAndEventProcessingTest`, unit tests | `BLOCKED` (live PostgreSQL concurrency IT skipped) |
| **Expired Refresh Token & Reuse Attack Recovery** | `RefreshTokenService.refresh` revokes entire token family with `noRollbackFor` on reuse detection; frontend `apiClient.ts` deduplicates 401 refresh via `refreshAccessTokenSingleFlight` and never retries unsafe writes. | `RefreshTokenServiceTest`, `workflows.test.tsx` | `BLOCKED` (live DB row lock IT skipped) |
| **Redis Outage & Backpressure Shedding (`429` / `503`)** | `ApiRateLimitAndBackpressureFilter` sheds elevated/critical load cleanly (`503` + `Retry-After` + `X-Backpressure-Level`) and degrades or fails closed per quota category; frontend `apiClient.ts` surfaces `retryAfterSeconds` and degraded banner cleanly without infinite retry loops. | `ReliabilityCacheAndRateLimitTest`, `ReliabilityWebSecuritySliceTest`, `apiClient.ts` | `BLOCKED` (live Redis container offline) |
| **SSE Transient Disconnect & Replay Reconnect** | `sseClient.ts` uses bounded exponential backoff (`1s`–`30s`) with `Last-Event-ID`, stops cleanly on unmount/abort (`workflows.test.tsx`), and invalidates project caches on reconnect (`useProjectSse.ts`). | `workflows.test.tsx` | `BLOCKED` (live SSE emitter IT skipped) |
| **Graceful Shutdown Drain** | `server.shutdown: graceful`, `lifecycle.timeout-per-shutdown-phase: 25s`, `GracefulShutdownLifecycle` drains executors & closes active SSE emitters cleanly. | `ResilienceExecutorShutdownTest`, `SseNotificationBrokerAdapter.closeAllConnections` | `BLOCKED` (live SIGTERM container drain blocked) |
