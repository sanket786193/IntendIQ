# ADR: Opaque Refresh Token Rotation with Family Reuse Detection

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

Long-lived sessions cannot rely solely on short-lived access tokens without forcing frequent re-logins. Simply issuing static long-lived refresh tokens exposes accounts to silent replay if a token is exfiltrated.

## Decision

Issue **256-bit `SecureRandom` opaque refresh tokens**, store only their **SHA-256 hashes** in PostgreSQL (`refresh_tokens`), and enforce single-use rotation per `family_id`:

- Each rotation acquires a pessimistic row lock (`SELECT ... FOR UPDATE`) to serialize concurrent refresh calls.
- Rotated tokens inherit the original family's **7-day absolute expiration** rather than extending indefinitely.
- Presenting a previously consumed (`used_at IS NOT NULL`) token revokes the entire `family_id` using `noRollbackFor` so the revocation persists even when returning `401 Unauthorized`.

## Consequences

- **Positive**: Prevents concurrent double-issuance race conditions, limits stolen token replay windows, and leaves zero raw tokens in database backups.
- **Trade-offs**: Two legitimate concurrent tabs refreshing the exact same token at the exact same millisecond will cause the second request to trigger family reuse revocation, requiring re-authentication.
