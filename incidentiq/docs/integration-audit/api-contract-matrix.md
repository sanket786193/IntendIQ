# Full-Stack API Contract Verification Matrix

- **Verification Method**: Systematic 1-for-1 source comparison of every method in `frontend/src/lib/endpoints.ts`, `frontend/src/lib/apiClient.ts`, `frontend/src/lib/sseClient.ts`, and `frontend/src/types/api.ts` against all 21 backend `@RestController` classes, their request/response DTO records, `@RequestParam`/`@PathVariable` bindings, HTTP status codes, pagination envelopes, and `GlobalExceptionHandler` RFC 9457 `ProblemDetail` structure.

---

## 1. Error & Real-Time Envelope Contracts

| Contract | Backend Source | Frontend Consumer | Status | Findings & Action |
|---|---|---|---|---|
| **RFC 9457 `ProblemDetail` & Field Errors** | `GlobalExceptionHandler.java`, `ProblemDetailFactory.java` (`errors` map) | `apiClient.ts` (`parseError`), `types/api.ts` | `FIXED` | Backend writes bean validation errors to `errors`; frontend `ProblemDetail` only typed `fieldErrors` and `parseError` ignored field maps (`DEF-INT-001`). Updated `api.ts` & `apiClient.ts` + Vitest regression test. |
| **Multipart Upload Payload Limit** | `application.yml` (`spring.servlet.multipart`), `GlobalExceptionHandler.java` | `KnowledgeBasePage.tsx`, `knowledgeApi.uploadFile` | `FIXED` | Spring default `1MB` limit blocked valid `<=10MB` runbooks and threw `500` on `MaxUploadSizeExceededException` (`DEF-INT-004`). Set `10MB`/`12MB` in `application.yml` and mapped `MaxUploadSizeExceededException` to `413` + MockMvc regression test. |
| **SSE Frame Schema (`/events/stream`)** | `ProjectEventsStreamController.java`, `SseNotificationBrokerAdapter.java`, `RealtimeStreamEvent` | `sseClient.ts`, `useProjectSse.ts` | `VERIFIED_CONTRACT` | `CONNECTED` frame, `:heartbeat` comments, `Last-Event-ID` support, `RealtimeStreamEvent` JSON (`eventId, eventType, projectId, incidentId, resourceType, resourceId, severity, title, occurredAt, data`) align cleanly. |
| **CORS Preflight (Management & Ingestion)** | `SecurityConfig.java` (`@Order(1)` & `@Order(2)`) | `apiClient.ts`, `Connect.tsx` | `FIXED` | `@Order(1)` missed `.cors(...)` and `X-IncidentIQ-API-Key` header in `allowedHeaders` (`DEF-INT-002`). Added CORS filter & header to `@Order(1)` + MockMvc preflight test. |

---

## 2. Module-by-Module Endpoint Contract Matrix

| Module | Endpoint | Method | Backend Auth / Role | Frontend Caller (`endpoints.ts`) | Contract Status & Notes |
|---|---|---|---|---|---|
| **Auth** | `/api/v1/auth/register` | `POST` | Public (`AuthRateLimiter`) | `authApi.register` | `VERIFIED_CONTRACT` (`RegisterRequest` -> `201 UserProfile`) |
| **Auth** | `/api/v1/auth/login` | `POST` | Public (`AuthRateLimiter`) | `authApi.login` | `VERIFIED_CONTRACT` (`LoginRequest` -> `AuthTokens`: `{accessToken, refreshToken, tokenType, expiresIn}`) |
| **Auth** | `/api/v1/auth/refresh` | `POST` | Public (Refresh Token) | `apiClient.ts` (`refreshAccessTokenSingleFlight`) | `VERIFIED_CONTRACT` (`RefreshTokenRequest` -> `AuthTokens`) |
| **Auth** | `/api/v1/auth/logout` | `POST` | Public/Token | `authApi.logout` | `VERIFIED_CONTRACT` (`{refreshToken}` -> `204`) |
| **Auth** | `/api/v1/auth/change-password` | `POST` | JWT Authenticated | `authApi.changePassword` | `VERIFIED_CONTRACT` (`{currentPassword, newPassword}` -> `204`) |
| **User** | `/api/v1/users/me` | `GET` | JWT Authenticated | `authApi.me` | `VERIFIED_CONTRACT` (`UserProfile`) |
| **Admin** | `/api/v1/admin/users` | `GET` | `ROLE_ADMIN` | `adminApi.listUsers` | `VERIFIED_CONTRACT` (`PagedResponse<AdminUserSummaryResponse>`) |
| **Admin** | `/api/v1/admin/messaging/replay/{outboxEventId}` | `POST` | `ROLE_ADMIN` | `adminApi.replayOutboxEvent` | `VERIFIED_CONTRACT` (`{reason}` -> `ReplayEventResponse`) |
| **Project** | `/api/v1/projects` | `GET`, `POST` | JWT / `VIEW_PROJECT`, Authenticated | `projectApi.list`, `projectApi.create` | `VERIFIED_CONTRACT` |
| **Project** | `/api/v1/projects/{projectId}` | `GET`, `PATCH` | `VIEW_PROJECT`, `MANAGE_PROJECT` | `projectApi.get`, `projectApi.update` | `VERIFIED_CONTRACT` |
| **Project** | `/api/v1/projects/{projectId}/archive`, `/restore` | `POST` | `OWNER` / `MANAGE_PROJECT` | `projectApi.archive`, `projectApi.restore` | `VERIFIED_CONTRACT` |
| **Project** | `/api/v1/projects/{projectId}/audit-logs` | `GET` | `MANAGE_PROJECT` | `projectApi.auditLogs` | `VERIFIED_CONTRACT` |
| **Membership** | `/api/v1/projects/{projectId}/members` | `GET`, `POST` | `VIEW_PROJECT`, `MANAGE_MEMBERS` | `projectApi.listMembers`, `addMember` | `VERIFIED_CONTRACT` (`{email, role}`) |
| **Membership** | `/api/v1/projects/{projectId}/members/{userId}` | `PATCH`, `DELETE` | `MANAGE_MEMBERS` | `updateMemberRole`, `removeMember` | `VERIFIED_CONTRACT` |
| **Membership** | `/api/v1/projects/{projectId}/transfer-ownership` | `POST` | `OWNER` | `projectApi.transferOwnership` | `VERIFIED_CONTRACT` (`{newOwnerUserId}`) |
| **Service** | `/api/v1/projects/{projectId}/services` | `GET`, `POST` | `VIEW_PROJECT`, `MANAGE_SERVICES` | `serviceApi.list`, `register` | `VERIFIED_CONTRACT` |
| **Service** | `/api/v1/projects/{projectId}/services/{serviceId}` | `GET`, `PATCH` | `VIEW_PROJECT`, `MANAGE_SERVICES` | `serviceApi.get`, `update` | `VERIFIED_CONTRACT` (empty strings normalized cleanly for `description`, `technologyStack`, `serviceVersion`) |
| **Service** | `/api/v1/projects/{projectId}/services/{serviceId}/enable\|disable\|archive` | `POST` | `MANAGE_SERVICES` | `serviceApi.enable\|disable\|archive` | `VERIFIED_CONTRACT` |
| **Credential** | `/api/v1/projects/{projectId}/services/{serviceId}/credentials` | `GET`, `POST` | `MANAGE_CREDENTIALS` | `serviceApi.listCredentials`, `createCredential` | `VERIFIED_CONTRACT` (returns plaintext `apiKey` once on create) |
| **Credential** | `/credentials/{credentialId}/rotate`, `/revoke` | `POST` | `MANAGE_CREDENTIALS` | `rotateCredential`, `revokeCredential` | `VERIFIED_CONTRACT` (`{expiresInDays}`) |
| **Ingestion** | `/api/v1/logs/ingest` | `POST` | `X-IncidentIQ-API-Key` (`INGESTION_SERVICE`) | `logApi.ingestWithApiKey` | `FIXED` (`IngestLogResponse` -> `{eventId, logId, status, ingestedAt}` `DEF-INT-003`) |
| **Ingestion** | `/api/v1/logs/ingest/batch` | `POST` | `X-IncidentIQ-API-Key` (`INGESTION_SERVICE`) | External clients / k6 | `VERIFIED_CONTRACT` (`IngestBatchLogsRequest`) |
| **Logs** | `/api/v1/projects/{projectId}/logs`, `/services/{serviceId}/logs`, `/logs/{logId}` | `GET` | `VIEW_LOGS` | `logApi.search`, `searchService`, `detail` | `FIXED` (`messageKeyword` & `correlationId` URL state sync fixed in `LogExplorerPage.tsx` `DEF-INT-005`) |
| **Detection** | `/api/v1/projects/{projectId}/detection-rules` (`/{ruleId}`, `/defaults`, `/enable\|disable\|archive\|suppress\|simulate`) | `GET`, `POST`, `PATCH` | `VIEW_DETECTION`, `MANAGE_DETECTION` | `detectionApi.*` | `VERIFIED_CONTRACT` (`RuleSimulationResponse`, `SuppressDetectionRuleRequest`) |
| **Detection** | `/api/v1/projects/{projectId}/detections` (`/{candidateId}`, `/evidence`) | `GET` | `VIEW_DETECTION` | `detectionApi.listDetections\|getDetection\|getDetectionEvidence` | `VERIFIED_CONTRACT` |
| **Incident** | `/api/v1/projects/{projectId}/incidents` (`/{incidentId}`, `/statistics`, `/acknowledge\|assign\|unassign\|investigate\|severity\|mitigate\|resolve\|reopen`) | `GET`, `POST`, `PATCH` | `VIEW_INCIDENTS`, `MANAGE_INCIDENTS` | `incidentApi.*` | `FIXED` (`REOPENED` removed from frontend `Incident['status']` union; `reopenedOnly=true` param verified) |
| **Incident Collab** | `/timeline`, `/assignments`, `/relationships`, `/comments`, `/evidence`, `/resolutions`, `/postmortem`, `/merge` | `GET`, `POST`, `PATCH`, `PUT`, `DELETE` | `VIEW_INCIDENTS`, `MANAGE_INCIDENTS` | `incidentApi.*` | `VERIFIED_CONTRACT` (`RELATED_TO` / `DUPLICATE_OF` match `IncidentRelationshipType`) |
| **AI Analysis** | `/incidents/{incidentId}/analyses` (`/{analysisId}`, `/evidence`, `/feedback`, `/jobs/{jobId}`, `/cancel`, `/retry`), `/ai/settings`, `/ai/usage` | `GET`, `POST`, `PUT` | `VIEW_ANALYSIS`, `TRIGGER_ANALYSIS`, `MANAGE_AI` | `analysisApi.*` | `VERIFIED_CONTRACT` |
| **RAG Knowledge** | `/knowledge/documents` (`/upload`, `/{documentId}`, `/versions`, `/chunks`, `/reindex`, `/verify`), `/indexing-jobs`, `/search`, `/statistics`, `/settings` | `GET`, `POST`, `PATCH`, `PUT`, `DELETE` | `VIEW_KNOWLEDGE`, `MANAGE_KNOWLEDGE` | `knowledgeApi.*` | `VERIFIED_CONTRACT` (`KnowledgeDocumentIngestionResponse` includes `document, version, indexingJob, deduplicated`) |
| **Notifications** | `/api/v1/notifications/**`, `/users/me/notification-preferences`, `/projects/{id}/notification-preferences`, `/notifications/integrations/**`, `/notifications/deliveries/**` | `GET`, `POST`, `PUT`, `PATCH`, `DELETE` | Authenticated / `VIEW_PROJECT` / `MANAGE_INTEGRATIONS` | `notificationApi.*` | `FIXED` (`retryDeliveryMut` error handling added `DEF-INT-006`; `expectedVersion` sent on integration toggle) |
| **Dashboard** | `/api/v1/projects/{projectId}/dashboard/overview\|incident-trends\|log-volume\|service-summary\|response-metrics\|ai-summary` | `GET` | `VIEW_DASHBOARD` | `dashboardApi.*` | `VERIFIED_CONTRACT` |
