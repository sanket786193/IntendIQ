# ADR: Stateless RS256 JWT Authentication via Spring Security OAuth2 Resource Server

- **Status**: Accepted
- **Date**: 2026-12-03

## Context

IncidentIQ needs stateless, verifiable API authentication compatible with future service extraction and standard Bearer token clients, without duplicating custom servlet JWT parsing filters.

## Decision

Use Spring Security's built-in OAuth2 Resource Server (`NimbusJwtEncoder` and `NimbusJwtDecoder`) with **RS256** asymmetric signing:

- Access tokens expire after **15 minutes** and carry minimal claims (`sub`, `iss`, `aud`, `roles`, `iat`, `exp`, `jti`).
- Private/public keys are loaded externally via `JWT_PRIVATE_KEY_LOCATION` and `JWT_PUBLIC_KEY_LOCATION`; missing keys fail fast in `dev` and `prod` profiles.
- `JwtDecoder` explicitly enforces RS256, timestamp, issuer (`incidentiq`), and audience (`incidentiq-api`).

## Consequences

- **Positive**: Asymmetric verification requires only the public key on resource-verifying components; leverages Spring Security's battle-tested filter chain.
- **Trade-offs**: Issued access tokens remain valid until expiration (up to 15 minutes) after logout or password change unless a future Redis `jti` denylist is added. Key rotation currently requires restarting with updated key files or adding a multi-kid JWKS endpoint later.
