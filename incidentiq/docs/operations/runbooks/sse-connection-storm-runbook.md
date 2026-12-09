# Runbook: SSE Connection Storm & Fan-Out Degradation

## Detection Signals
- High HTTP `429` (`Maximum SSE connections reached for project/user`) or Redis Pub/Sub degradation warnings.

## Controls & Recovery
1. Per-project (`100`) and per-user (`5`) connection bounds plus distributed `SSE_CONNECTION` token bucket protect Tomcat worker threads from connection exhaustion.
2. Frontend `AppShell` pauses polling while backgrounded (`document.visibilityState === 'hidden'`) and `SseNotificationBrokerAdapter` revalidates project membership periodically (`60s`).
3. Verify Redis Pub/Sub channel `incidentiq:v1:realtime:sse` connectivity (`redis-cli pubsub channels`).
4. Graceful shutdown closes all registered `SseEmitter` instances cleanly via `GracefulShutdownLifecycle`.
