# IncidentIQ Demo Security & Isolation Controls

| Control | Implementation | Verification |
|---|---|---|
| **Session Tenant Isolation** | Every backend demo request validates `X-IncidentIQ-Demo-Token` via constant-time `MessageDigest.isEqual` over SHA-256 hash; Session B token is rejected (`403 Forbidden`) against Session A. | `DemoWorkspaceServiceTest`, `DemoWebSecuritySliceTest` |
| **Zero Production Data Access** | `com.incidentiq.demo` never injects `ProjectRepository`, `UserRepository`, `LogEventRepository`, `IncidentRepository`, or external integration secrets. | `ArchitectureFitnessTest`, code inspection |
| **Zero External Alert Delivery** | Demo notifications remain strictly in-session with `externalDeliverySuppressed = true`; `EmailNotificationChannelAdapter` and `WebhookNotificationChannelAdapter` are never invoked. | `DemoWorkspaceServiceTest` |
| **Rate Limits & Resource Bounds** | `InMemoryDemoRateLimiter` enforces `sessions-per-hour-per-ip=20` and `simulations-per-minute=6`; `max-active-sessions=100` LRU-bounds session count; `max-simulations-per-session=12`. | `DemoWorkspaceServiceTest` (`RATE_LIMITED`, `QUOTA_EXCEEDED`) |
| **AI Quota & Mode Labeling** | `max-ai-analyses-per-session=5` bounds AI triggers cleanly and stamps `mode: "DETERMINISTIC_DEMONSTRATION"` (never impersonates OpenAI/Ollama). | `DemoWorkspaceServiceTest`, `f5-release.test.tsx` |
| **Automatic Expiration & Scoped Cleanup** | `DemoCleanupScheduler` (`PT5M`) invokes `purgeExpiredSessions()` deleting only expired entries in `InMemoryDemoSessionRepository` without touching PostgreSQL tables. | `DemoWorkspaceServiceTest` (`MutableClock`) |
| **Production Default Off** | `application-prod.yml` sets `incidentiq.demo.enabled: false`; `SecurityConfig` keeps `/api/v1/demo/**` denied unless opted in. | `application-prod.yml`, `SecurityConfig.java` |
