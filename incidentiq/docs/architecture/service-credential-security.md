# Service Credential Security Architecture (Phase 03)

## 1. Credential Format & Cryptographic Design

```text
iiq_<env>_<keyId>.<secret>
example: iiq_prod_a7x9k2m4p1q8.R9x...256-bit-url-safe-base64...
```

- `<env>`: `dev`, `stg`, or `prod`.
- `<keyId>`: 12-character public identifier stored in `service_credentials.key_identifier` (`UNIQUE`) for O(1) lookup.
- `<secret>`: 32 bytes (256 bits) generated via `SecureRandom`, URL-safe Base64 encoded.
- **Storage**: Only `secret_hash` (SHA-256 hex, or HMAC-SHA-256 when `SERVICE_CREDENTIAL_HMAC_SECRET` is configured) and `display_prefix` (`iiq_prod_a7x9****`) are stored. Plaintext secrets are returned **once** upon creation or rotation with `Cache-Control: no-store`.

---

## 2. Credential Lifecycle & Rotation Flows

```mermaid
sequenceDiagram
    actor Maint as OWNER / MAINTAINER
    participant Ctrl as ServiceCredentialController
    participant UC as ServiceCredentialService
    participant SvcRepo as ServiceRepositoryPort
    participant CredRepo as ServiceCredentialRepositoryPort
    participant Crypto as ServiceCredentialCryptoPort

    Maint->>Ctrl: POST .../credentials/{credentialId}/rotate
    Ctrl->>UC: rotate(command)
    UC->>SvcRepo: findByIdAndProjectIdForUpdate(serviceId, projectId)
    UC->>CredRepo: findByIdAndServiceIdForUpdate(credentialId, serviceId) [FOR UPDATE]
    alt Credential already REVOKED
        UC-->>Ctrl: 409 Conflict
    else Credential ACTIVE & Service ACTIVE & Project ACTIVE
        UC->>CredRepo: mark old REVOKED
        UC->>Crypto: generate(service.environment)
        UC->>CredRepo: saveNew(replacement with rotatedFromId)
        UC-->>Ctrl: 200 OK (Cache-Control: no-store, new apiKey once)
    end
```

---

## 3. Immediate Rotation & Verification Semantics

- **Immediate Revocation on Rotation**: Rotating a credential revokes the old credential immediately in the same atomic transaction. Clients must update their runtime configuration with the new `apiKey` (multi-key overlap can be achieved prior to rotation by creating a second active credential up to `max-active-per-service`, default `5`).
- **Verification (`VerifyServiceCredentialUseCase`)**: Parses format, verifies constant-time hash equality (`MessageDigest.isEqual`), checks `status == ACTIVE`, `expiresAt > now`, `service.status == ACTIVE`, and `project.status == ACTIVE`.
- **Management API Isolation**: `SecurityConfig` accepts only RS256 Bearer JWTs; service API keys cannot authorize management APIs.
