# Frontend State Synchronization, Query Cache & Error Handling Verification

- **Scope Verified**: `AuthContext.tsx`, `ProjectContext.tsx`, `ProjectScopeGuard.tsx`, `apiClient.ts`, `queryClient.ts`, `IncidentDetailPage.tsx`, `LogExplorerPage.tsx`, `DetectionRulesPage.tsx`, `ServiceDetailPage.tsx`, `NotificationsPage.tsx`
- **Status**: `VERIFIED` (`npm run typecheck`, `26/26` Vitest tests, `vite build`)

---

## 1. Cache Isolation, Race Protection & URL State Sync

| Mechanism | Verification Result | File Evidence |
|---|---|---|
| **Logout Cache & Storage Wipe** | `AuthContext.logout()` invokes `/api/v1/auth/logout`, resets in-memory `accessToken`, wipes `sessionStorage` (`iiq_auth_tokens`, `setup-${user.id}`), clears `localStorage` `iiq_active_project`, and calls `appQueryClient.clear()`. | `AuthContext.tsx`, `ui-workflows.test.tsx` |
| **Canonical Project Scoping & Project Switching** | Routes use `/projects/:projectId/...` wrapped by `ProjectScopeGuard`, preventing cross-tenant mix-ups. Switching `projectId` triggers route-param isolation in React Query keys (`['incidents', projectId]`, `['logs', projectId, ...]`), cancels stale abortable `LogExplorerPage` queries (`AbortSignal`), and clears ephemeral form/selection state via `useEffect(..., [projectId])`. | `ProjectScopeGuard.tsx`, `App.tsx`, `LogExplorerPage.tsx`, `DetectionRulesPage.tsx`, `IncidentDetailPage.tsx` |
| **Single-Flight 401 Refresh & No Mutation Replay** | Concurrent 401 reads share a single `refreshAccessTokenSingleFlight()` promise; failed POST/PATCH/PUT/DELETE mutations NEVER replay automatically after refresh (`workflows.test.tsx`). | `apiClient.ts`, `workflows.test.tsx` |
| **RFC 9457 Field Error Extraction (`DEF-INT-001`)** | `parseError()` in `apiClient.ts` now extracts backend `data.errors` (`ProblemDetailFactory` validation map) and formats field-level validation failures cleanly in `ApiError.message` (`workflows.test.tsx`). | `apiClient.ts`, `types/api.ts`, `workflows.test.tsx` |
| **Log Explorer URL Persistence (`DEF-INT-005`)** | `LogExplorerPage.tsx` initializes & preserves `serviceId`, `environment`, `level`, `traceId`, `correlationId`, and `keyword` cleanly in URL search params and validates date inputs before `toISOString()` (`ui-workflows.test.tsx`). | `LogExplorerPage.tsx`, `ui-workflows.test.tsx` |
| **In-Page Destructive Confirmations & Toast Feedback** | Native `<dialog>` `ConfirmDialog` replaces browser `confirm()` across incident/member/service/credential/integration/knowledge mutations; `ToastProvider` + `onError` handlers report successes and errors (`DEF-INT-006`). | `ConfirmDialog.tsx`, `NotificationsPage.tsx`, `ui-workflows.test.tsx` |
