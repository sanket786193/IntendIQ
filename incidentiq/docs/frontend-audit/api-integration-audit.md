# API Integration Audit

Cross-checked every client method in `src/lib/endpoints.ts` and `src/types/api.ts` against `docs/api/openapi.json` (`src/types/openapi.d.ts`) and Spring Boot controllers:

- **Zero Invented Endpoints**: All client calls target documented `/api/v1/**` routes. Capabilities absent from the backend (password reset/forgot password, `PATCH /users/me` profile edits, notification archiving, flat project-wide `/analyses` list, email/Slack "test send", runtime host liveness probes) remain intentionally omitted and documented in `docs/frontend/known-limitations.md`.
- **Newly Surfaced Backend Contracts**:
  - `POST /api/v1/projects/{projectId}/incidents/{incidentId}/relationships` (`RELATED_TO`, `DUPLICATE_OF`) in `Investigation.tsx` (`IncidentTools`).
  - `PATCH /api/v1/projects/{projectId}/knowledge/documents/{documentId}` in `KnowledgeDocumentDetailPage.tsx`.
  - `PUT /api/v1/projects/{projectId}/ai/settings` and `PUT /api/v1/projects/{projectId}/knowledge/settings` full parameter controls (provider, model, token budget, max jobs/day, RAG strategy, top-K) in `ProjectSettingsPage.tsx`.
  - `GET /api/v1/projects/{projectId}/services/{serviceId}/logs` in `ServiceDetailPage.tsx` (`LogExplorerPage lockedServiceId`).
  - `GET /api/v1/projects/{projectId}/detections` and `/{candidateId}/evidence` in `DetectionRulesPage.tsx`.
- **DTO Alignment Verified**:
  - `REOPENED_ONLY` filter sends `reopenedOnly=true` rather than invalid `status=REOPENED` enum (`app.test.tsx`).
  - `simulateRule` sends ISO-8601 `startTime`/`endTime` and `maximumEvents: 1000` (`app.test.tsx`).
  - `resolve` sends `rootCauseStatus: 'CONFIRMED' | 'UNKNOWN'` and `expectedVersion` (`app.test.tsx`).
  - `RuleEditor` sends signal-specific threshold fields (e.g. `latencyThresholdMs` without `threshold` for `LATENCY_THRESHOLD`) (`workflows.test.tsx`).
