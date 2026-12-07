# Architecture Decision Record: Unified Circuit Breakers, Bulkhead Isolation & Adaptive Backpressure

## Status
Accepted (Phase 11)

## Context
Slow or failing external dependencies (OpenAI/Ollama LLMs, embedding endpoints, SMTP/Slack/Webhook targets) or database/outbox saturation can exhaust Tomcat request threads and cause cascading failures.

## Decision
1. Consolidate outbound dependency protection behind `CircuitBreakerPort` / `UnifiedCircuitBreakerAdapter` using thread-safe sliding-window `CLOSED -> OPEN -> HALF_OPEN` state machines with bounded probe counts and low-cardinality Micrometer gauges (`llm:openai`, `llm:ollama`, `embedding:openai`, `embedding:ollama`, `notification:smtp`, `notification:slack`, `notification:webhook`).
2. Isolate async AI, notification, and maintenance workers onto bounded `ThreadPoolTaskExecutor` bulkheads with `TaskDecorator` MDC propagation (`WorkloadBulkheadConfig`).
3. Introduce `BackpressureCoordinatorAdapter` monitoring HikariCP active utilization, outbox backlog, queue utilization, and JVM heap with hysteresis (`SloDefinitions.evaluateWithHysteresis`) so non-critical compute sheds at `ELEVATED` (75%) and critical ingestion sheds cleanly (`429`/`503` + `Retry-After`) before database collapse at `CRITICAL` (90%), while keeping auth/dashboard/health probes protected.
4. Coordinate clean teardown (`KafkaListenerEndpointRegistry`, SSE connections, Redis listeners) via `GracefulShutdownLifecycle` (`SmartLifecycle`) and Spring Boot `server.shutdown: graceful`.
