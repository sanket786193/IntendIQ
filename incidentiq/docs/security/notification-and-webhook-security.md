# Phase 10 Security: SSRF, Secret Encryption & SSE Auth

1. **SSRF Protection (`WebhookUrlValidator`)**: Outbound Slack and Webhook URLs require `https://` (unless explicitly overridden in test config), disallow embedded `user:pass@` credentials, reject `localhost`/`.internal`/`.local`, reject loopback/link-local (`169.254.169.254` metadata)/RFC-1918/multicast/IPv6 ULA ranges across DNS resolution (`InetAddress.getAllByName`), and disable HTTP redirects (`Redirect.NEVER`).
2. **Webhook Integrity (`HmacSignatureSigner`)**: Outbound webhooks include `X-IncidentIQ-Timestamp` and `X-IncidentIQ-Signature: sha256=<hmac>` computed over `<epochSeconds>.<payload>`.
3. **Secret Protection (`AesSecretCipherAdapter`)**: Webhook target URLs and signing secrets are AES-256-GCM encrypted in PostgreSQL and never returned in API responses (`maskedTargetUrl` + `signingSecretConfigured` only).
4. **Template & Email Hardening (`NotificationContentSanitizer`, `NotificationTemplateService`, `EmailNotificationChannelAdapter`)**: HTML entities escaped, secrets redacted, and CR/LF stripped from email headers/subjects to prevent header injection.
5. **JWT-Header SSE (`ProjectEventsStreamController` + `frontend/src/lib/sseClient.ts`)**: Streams authenticate solely via `Authorization: Bearer <token>` over `fetch` `ReadableStream` (never `?token=` URL parameters).
