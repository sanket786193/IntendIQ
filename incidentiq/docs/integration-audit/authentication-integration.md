# Authentication, Authorization & Session Security Verification

- **Modules Verified**: `auth`, `user`, `security`, `frontend/src/lib/apiClient.ts`, `frontend/src/context/AuthContext.tsx`, `frontend/src/app/ProjectScopeGuard.tsx`
- **Status**: `VERIFIED_CODE_AND_SLICE` (MockMvc & Vitest verified; live PostgreSQL integration tests `AuthPostgresIntegrationTest` blocked by offline Docker).

---

## 1. End-to-End Authentication & Token Lifecycle Verification

| Step | Backend Contract | Frontend Integration | Verification Evidence |
|---|---|---|---|
| **Registration** | `AuthController.register` -> `Argon2PasswordEncoder` (`memoryKb=16384` dev / `65536` prod) + `AuthRateLimiterPort` (`register-per-ip-limit=5`) | `AuthPages.tsx` -> `authApi.register` | `WebSecuritySliceTest`, `JwtTokenAndAuthorizationTest`, `app.test.tsx` (`8/8`) |
| **Login & JWT Issuance** | `LoginService` equalizes nonexistent-email timing with `DUMMY_ARGON2_HASH`; issues RS256 access token (`issuer=incidentiq`, `audience=incidentiq-api`, `15m`) + opaque refresh token | `tokenStore.set` keeps `accessToken` in JS memory / `sessionStorage` (`iiq_auth_tokens`), never URLs | `LoginServiceTest`, `JwtConfig` (`NimbusJwtDecoder` checks RS256 + `exp` + `iss` + `aud`) |
| **Refresh Token Rotation & Reuse Detection** | `RefreshTokenService.refresh` uses pessimistic lock (`findByTokenHashForUpdate`), `noRollbackFor = {InvalidRefreshTokenException, RefreshTokenExpiredException, AccountDisabledException, AccountLockedException}`, revokes whole family on `existingToken.isUsed()` reuse, audits `REFRESH_TOKEN_REUSE_DETECTED` | `apiClient.ts` `refreshAccessTokenSingleFlight()` deduplicates concurrent 401 refresh calls via shared `refreshPromise`; **retries GET/HEAD only once** after refresh and never replays POST/PATCH/DELETE mutations (`workflows.test.tsx` line 21) | `RefreshTokenServiceTest`, `workflows.test.tsx` |
| **Logout & Cache Isolation** | `AuthController.logout` revokes refresh token family | `AuthContext.logout()` revokes server session, wipes `iiq_auth_tokens`, removes `iiq_active_project` and `setup-${user.id}`, clears `appQueryClient` cache | `ui-workflows.test.tsx` |
| **Project RBAC & Cross-Tenant Enforcement** | `ProjectAccessPort.requireAccess` (`OWNER`, `MAINTAINER`, `RESPONDER`, `VIEWER`) enforced inside backend use cases & controllers; cross-project UUIDs return `403` / `404` | `ProjectScopeGuard` enforces membership and `OWNER`/`MAINTAINER` for `requiresManage` routes, redirecting to `/forbidden` (`403`) | `ProjectAndServiceWebSecurityTest`, `IncidentWebSecuritySliceTest`, `ui-workflows.test.tsx` |
| **Service API Key Chain (`@Order(1)`)** | `SecurityConfig.ingestionSecurityFilterChain` isolates `/api/v1/logs/ingest/**` from human JWTs via `ServiceApiKeyAuthenticationFilter` + HMAC-SHA256 verification + `ServiceCredentialAttemptLimiter` | `Connect.tsx` sends `X-IncidentIQ-API-Key` header in memory only (never stored in browser storage); CORS preflight fix (`DEF-INT-002`) verified | `IngestionWebSecuritySliceTest` |

---

## 2. Residual Limitations

- `AuthPostgresIntegrationTest` (pessimistic lock concurrency under PostgreSQL `SELECT FOR UPDATE` & multi-project SQL isolation) could not execute without Docker Desktop.
- `apiClient` stores refresh tokens in `sessionStorage` for reload survival when no cross-origin HttpOnly cookie endpoint exists on the backend (`AuthController` accepts JSON `{refreshToken}`). Documented as a deliberate contract boundary.
