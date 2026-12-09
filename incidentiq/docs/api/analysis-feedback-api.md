# Analysis Feedback API (`AnalysisController`)

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/feedback`

## Submit Human Reviewer Feedback

`POST /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/feedback` (`MANAGE_INCIDENTS` — `OWNER`, `MAINTAINER`, `RESPONDER`)

Request body:
```json
{
  "feedbackType": "INCORRECT_HYPOTHESIS",
  "rating": 2,
  "rejectedHypothesisId": "H1",
  "comments": "Database CPU was idle; downstream TLS handshake timed out instead."
}
```

Constraints:
- `feedbackType` (`@NotBlank`): `HELPFUL`, `NOT_HELPFUL`, `INCORRECT_HYPOTHESIS`, `INSUFFICIENT_EVIDENCE`, `UNSAFE_RECOMMENDATION`.
- `rating`: optional integer `1..5`.
- `rejectedHypothesisId`: if supplied, must match a `hypothesisId` present on the target `incident_analyses` record (`400 Bad Request` otherwise).
- `comments`: sanitized via `ContextSanitizer` (<= 2000 chars).

Returns `201 Created` with `Location` header and `AnalysisFeedbackResponse`.

## List Feedback for an Analysis

`GET /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/feedback` (`VIEW_INCIDENTS`)

Returns `AnalysisFeedbackResponse[]` ordered by `createdAt` descending.
