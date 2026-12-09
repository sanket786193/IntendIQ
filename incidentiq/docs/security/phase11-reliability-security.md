# Phase 11 Reliability & Observability Security Controls

1. **Zero Secret Caching**: JWT access/refresh tokens, Argon2 password hashes, API key secrets, and encrypted webhook/Slack secrets are strictly excluded from Redis cache layers.
2. **Authorization Before Cache**: All cached use cases execute RBAC checks (`requireAccess(...)`) prior to cache lookup, strip user roles from shared project snapshots, and scope dashboard overview keys by `(projectId, actingUserId, range)`.
3. **Spoofing-Resistant Client IP Extraction**: `TrustedProxyClientIpResolver` walks `X-Forwarded-For` right-to-left skipping only configured `trusted-proxies` CIDRs, ignoring spoofed headers from untrusted peers.
4. **Actuator Protection**: `/actuator/health`, `/actuator/health/liveness`, and `/actuator/health/readiness` are public without exposing stack traces (`show-details: when_authorized`), while `/actuator/prometheus` and `/actuator/metrics/**` require `ROLE_ADMIN` by default (`INCIDENTIQ_METRICS_ALLOW_UNAUTHENTICATED=false`).
5. **Log Sanitization**: `StructuredJsonLogbackEncoder` neutralizes CRLF log injection and masks `Bearer ...` tokens, passwords, and API key values.
6. **Frontend Session Isolation**: Logout & 401 expiry clear both session token storage and `appQueryClient.clear()` so cached project state never leaks across sessions.
