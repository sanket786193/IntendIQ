# Security Architecture (Phase 02)

## 1. Security Controls Overview

- **Stateless Bearer Authentication**: `SessionCreationPolicy.STATELESS` with Spring Security OAuth2 Resource Server (`NimbusJwtDecoder` validating RS256 signatures, `iss`, `aud`, and `exp`).
- **Password Hashing**: `DelegatingPasswordEncoder` defaulting to **Argon2id** (`Argon2PasswordEncoder` via BouncyCastle) with configurable memory/iterations/parallelism and transparent re-hashing on login (`upgradeEncoding`).
- **Password Policy**: NIST SP 800-63B aligned (`PasswordPolicyValidator`: 12–128 chars, passphrase-friendly, rejects weak/common passwords and email-derived passwords without silent truncation).
- **HTTP Security Headers**: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, and `Cache-Control: no-store` on token responses.
- **Unified Error Contract**: RFC 9457 `ProblemDetail` produced by both `GlobalExceptionHandler` and `CustomAuthenticationEntryPoint` / `CustomAccessDeniedHandler` with `correlationId` and zero stack-trace/SQL leakage.

---

## 2. Global RBAC vs Future Project-Scoped RBAC

### Global Platform Roles (Implemented in Phase 02)

| Role | Spring Authority | Scope & Permissions |
|---|---|---|
| `USER` | `ROLE_USER` | Default role assigned on public registration; access to `/api/v1/users/me` and `/api/v1/auth/change-password`. |
| `ADMIN` | `ROLE_ADMIN` | Global platform administration (`/api/v1/admin/**`). Cannot be self-assigned via public registration. |

### Future Project-Scoped Roles (Planned — Project Management Module)

| Project Role | Planned Responsibility |
|---|---|
| `OWNER` | Project ownership and membership administration |
| `MAINTAINER` | Service and incident management |
| `RESPONDER` | Incident acknowledgment and resolution |
| `VIEWER` | Read-only project access |

> [!IMPORTANT]
> Global roles (`roles` / `user_roles`) and project-scoped roles remain strictly separated. Project roles will never be stored as global user roles.

---

## 3. Endpoint Authorization Matrix

| Method & Path | Access Policy |
|---|---|
| `POST /api/v1/auth/register` | Public (rate-limited) |
| `POST /api/v1/auth/login` | Public (rate-limited) |
| `POST /api/v1/auth/refresh` | Opaque refresh token validation (rate-limited) |
| `POST /api/v1/auth/logout` | Valid JWT or valid opaque refresh token |
| `GET /actuator/health` | Public (`show-details: never`) |
| `GET /api/v1/users/me` | Authenticated |
| `POST /api/v1/auth/change-password` | Authenticated |
| `/api/v1/admin/**` | `hasRole("ADMIN")` (filter chain + `@PreAuthorize`) |
| Any other endpoint | **Deny by default** (`anyRequest().denyAll()`) |

---

## 4. Threat Model & Mitigations

| Threat | Mitigation Implemented |
|---|---|
| **Privilege Escalation via Registration** | `RegisterRequest` accepts no role field; `User.register(...)` hardcodes `Role.USER`. |
| **Account Enumeration** | `LoginService` executes dummy Argon2id check when user is missing and returns identical `"Invalid authentication credentials"` message; account status is checked only after password verification. |
| **Refresh Token Theft / Replay** | Tokens are 256-bit `SecureRandom` values stored only as SHA-256 hashes. `SELECT ... FOR UPDATE` serializes concurrent refreshes; reuse of a consumed token immediately commits family-wide revocation (`noRollbackFor`). |
| **Brute Force / Credential Stuffing** | `InMemoryAuthRateLimiter` caps registration, login, failed login attempts, and refreshes per IP/email with expiring windows and bounded memory (`maxEntries`), returning `429` + `Retry-After` without permanent account lockout. |
| **Header Spoofing** | Rate limiting reads `HttpServletRequest.getRemoteAddr()` and never trusts arbitrary `X-Forwarded-For` headers. |
| **Audit Loss on Auth Rollback** | `AuthAuditLogPersistenceAdapter` uses `Propagation.REQUIRES_NEW` so `LOGIN_FAILED`, `ACCESS_DENIED`, and `REFRESH_TOKEN_REUSE_DETECTED` persist even if the caller fails. |

---

## 5. Known Limitations & Planned Hardening

- **Access Token Revocation Window**: Stateless JWTs remain valid up to `15m` (`access-token-expiration`) after logout or password change until Redis-backed `jti` denylisting or short-lived token introspection is introduced.
- **Single-Instance Rate Limiting**: `InMemoryAuthRateLimiter` protects one application instance; multi-instance deployments will swap in a Redis implementation behind `AuthRateLimiterPort`.
- **Key Rotation**: Currently loads a single RSA public/private key pair from PEM resources; future JWKS/multi-kid key rotation can extend `JwtConfig` without changing domain/application layers.
- **Planned Features (Out of Phase 02 Scope)**: Email-based password reset, MFA/TOTP, and OAuth2 social login flows.
