# ADR: Defense-in-Depth Log Sanitization Strategy

## Status
Accepted (Phase 04)

## Context
Structured logs and exception stack traces frequently capture sensitive credentials (passwords, Bearer JWTs, API keys, database URI passwords, PEM keys, payment card PANs), creating data-leakage risk if stored unredacted in logs.

## Decision
1. Perform mandatory defense-in-depth sanitization in the domain layer (`LogSanitizer` + `LogSanitizationPolicy`) *before* computing `content_fingerprint` and before persistence:
   - Mask values of sensitive keys recursively across nested maps/lists (including configurable `extraSensitiveKeys`).
   - Apply bounded, linear-time regexes (`LogSanitizer`) without nested quantifiers (ReDoS-safe) across `message`, `stackTrace`, and string attributes for PEM private keys, URI credentials, IncidentIQ keys, Bearer tokens, JWTs, sensitive `key=value`/`key:value` pairs, and Luhn-validated payment card numbers.
2. Compute `content_fingerprint` over the *sanitized* representation so retried logs containing identical redacted credentials still fingerprint identically.

## Consequences
- Prevents raw credentials from ever reaching PostgreSQL `log_events` or `query` API responses.
- Luhn validation avoids over-redacting unrelated 13–19 digit order or transaction IDs.
