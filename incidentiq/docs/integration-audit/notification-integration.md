# Notification Delivery, Security & Real-Time SSE Verification

- **Modules Verified**: `notification`, `frontend/src/hooks/useProjectSse.ts`, `frontend/src/lib/sseClient.ts`, `frontend/src/pages/NotificationsPage.tsx`
- **Status**: `VERIFIED_CODE_AND_UNIT` (`NotificationDomainAndRoutingTest`, `NotificationAndDashboardWebSecuritySliceTest`, `workflows.test.tsx` pass; live `NotificationDashboardSsePostgresKafkaIntegrationTest` & Mailpit SMTP blocked offline).

---

## 1. Notification Routing, Channel Hardening & Delivery Guarantees

1. **Event-Driven Routing (`KafkaNotificationConsumer.java`)**:
   - Consumes `incidents-created`, `incidents-updated`, `analysis-completed`, `analysis-failed`, `knowledge-indexing-completed`, and `knowledge-indexing-failed` using `consumer_receipts` `(consumer_group, event_id)` deduplication.
   - Maps domain events cleanly into `NotificationTriggerEvent` with `/projects/{projectId}/incidents/{incidentId}` and `/projects/{projectId}/knowledge` navigation URLs.
2. **Email & Webhook Channel Security**:
   - **Email (`EmailNotificationChannelAdapter.java`)**: RFC 5321/5322 multipart/alternative adapter with STARTTLS/TLS, CRLF header injection sanitization (`sanitizeHeaderAddress`, `NotificationContentSanitizer.singleLine`), and `notification:smtp` Resilience4j circuit breaker.
   - **Webhook & Slack (`WebhookNotificationChannelAdapter.java`, `WebhookUrlValidator.java`, `AesSecretCipherAdapter.java`)**: Encrypts URLs & signing secrets at rest with AES-256-GCM; rejects non-HTTPS (when `allowPrivateTargets=false`), embedded userinfo (`user:pass@`), RFC-1918/loopback/link-local/metadata IPs (`169.254.169.254`), and DNS rebinding; signs payloads with `X-IncidentIQ-Signature` HMAC + disables HTTP redirects (`Redirect.NEVER`).
   - **Frontend Delivery Retry Feedback (`DEF-INT-006`)**: Added error reporting (`onError`) to `retryDeliveryMut` in `NotificationsPage.tsx` and verified `expectedVersion` optimistic concurrency payload on integration enable/disable toggles.
3. **Real-Time SSE Streaming (`SseNotificationBrokerAdapter` <-> `sseClient.ts` <-> `useProjectSse.ts`)**:
   - Uses authenticated Fetch `ReadableStream` (`Authorization: Bearer` header — no JWT tokens in URLs!) with `Last-Event-ID` support, exponential backoff (`1s`–`30s`), deduplication buffer (256 IDs), periodic `:heartbeat` comments (`20s`), and periodic project membership revalidation (`60s`) closing streams on revoked access.
   - Frontend `useProjectSse.ts` invalidates scoped React Query keys (`['incidents', projectId]`, `['analyses', projectId]`, `['knowledge', projectId]`, `['dashboard', projectId]`, `['notifications']`) when matching frames arrive.
