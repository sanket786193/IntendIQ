# Investigation Jobs API (`AnalysisController`)

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}/analyses`

All endpoints require Bearer JWT authentication (`Authorization: Bearer <jwt>`). Service API keys are rejected (`401`).

## Trigger Manual AI Investigation

`POST /api/v1/projects/{projectId}/incidents/{incidentId}/analyses` (`REQUEST_ANALYSIS` — `OWNER`, `MAINTAINER`, `RESPONDER`)

Optional header: `Idempotency-Key` (max 128 chars; also accepted via body `idempotencyKey`).

Request body (all fields optional):
```json
{
  "investigationType": "ROOT_CAUSE_ANALYSIS",
  "includeTimeline": true,
  "includeRelatedTraceLogs": true,
  "reason": "Analyze checkout timeout spike",
  "idempotencyKey": "manual-rca-001"
}
```

Response: `202 Accepted` returning `InvestigationJobResponse` with `statusUrl` polling link and initial `status = QUEUED`. Enforces per-project manual rate limit (`429`) and daily/monthly budgets (`400` / `AnalysisBudgetExceededException`).

## Poll Investigation Job Status

`GET /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId}` (`VIEW_INCIDENTS`)

Returns `200 OK` with `InvestigationJobResponse` (`status`, `provider`, `model`, `promptVersion`, `attemptCount`, `maxAttempts`, `failureCode`, `sanitizedErrorSummary`, timestamps, `version`).

## Cancel Investigation Job

`POST /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId}/cancel` (`REQUEST_ANALYSIS`)

`RESPONDER` callers can only cancel jobs they requested (`requestedBy == actingUserId`) or unassigned automatic jobs; `OWNER` and `MAINTAINER` can cancel any non-terminal project job.

## Retry Failed or Cancelled Investigation

`POST /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/jobs/{jobId}/retry` (`REQUEST_ANALYSIS`)

Creates a new `MANUAL` `InvestigationType.REANALYSIS` job for terminal `FAILED` or `CANCELLED` jobs and returns `202 Accepted`.
