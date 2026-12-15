# Authentication Audit

Reviewed `src/lib/apiClient.ts`, `src/context/AuthContext.tsx`, `src/context/ProjectContext.tsx`, `src/pages/AuthPages.tsx`, and `src/App.tsx`:

- **Token Storage**: Access JWT stays strictly in module memory (`let accessToken = ''` in `apiClient.ts`); rotating refresh token persists in tab-scoped `sessionStorage` (`iiq_auth_tokens`) without exposing access tokens to `localStorage` or URL query strings.
- **Single-Flight Refresh Lock**: Concurrent `401` callers await a single shared `refreshPromise` (`refreshAccessTokenSingleFlight`). Verified by Vitest (`app.test.tsx`: concurrent `/projects` + `/notifications/unread-count` coalesce to 1 `/api/v1/auth/refresh` request).
- **Safe Retry Policy**: `apiRequest` retries `401` after refresh ONLY on `GET` and `HEAD` requests (`isSafeIdempotentRead`), preventing accidental duplicate state mutations on `POST`/`PATCH`/`PUT`/`DELETE` (`workflows.test.tsx`).
- **Session Cleanup on Logout / Expiry (`DEF-FE-001` Fixed)**: `AuthContext.logout()` and `ProjectContext` clear `tokenStore`, `appQueryClient.clear()`, `localStorage` `iiq_active_project`, and `sessionStorage` `setup-${user.id}` to prevent stale cross-account UI state.
- **No Open Redirects**: `LoginPage` navigates exclusively to internal static target `/dashboard` (`-> /projects/:id/overview`), and `RegisterPage` navigates to `/onboarding`.
