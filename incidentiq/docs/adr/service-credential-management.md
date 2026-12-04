# ADR: Service Credential Format, Hashing, and Atomic Rotation

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

Monitored microservices require API keys to authenticate future log ingestion requests (Phase 04) without coupling ingestion credentials to user JWTs or storing plaintext secrets.

## Decision

Issue structured tokens (`iiq_<env>_<12-char-keyId>.<256-bit-SecureRandom-secret>`):

- Index `key_identifier` uniquely for O(1) database lookup without scanning hashes.
- Store only `secret_hash` (SHA-256 hex or HMAC-SHA-256 when `SERVICE_CREDENTIAL_HMAC_SECRET` is configured) and compare via constant-time `MessageDigest.isEqual`.
- Return plaintext `apiKey` once on creation/rotation with `Cache-Control: no-store`.
- Serialize rotation with `SELECT ... FOR UPDATE` on `service_credentials` and immediately revoke the rotated key.

## Consequences

- **Positive**: Database dumps expose zero reusable credentials; concurrent rotations cannot create two active successors; service credentials cannot access JWT-protected management APIs.
- **Trade-offs**: Immediate revocation on rotation requires clients to update their key (or create a second active key before rotating the first).
