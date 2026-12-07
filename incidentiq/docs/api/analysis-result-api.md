# Analysis Results & Evidence Verification API (`AnalysisController`)

Base path: `/api/v1/projects/{projectId}/incidents/{incidentId}/analyses`

## List Analyses for an Incident

`GET /api/v1/projects/{projectId}/incidents/{incidentId}/analyses?page=0&size=20` (`VIEW_INCIDENTS`)

Returns paginated `PagedResponse<AnalysisResultResponse>` ordered reverse chronologically (`size` capped at 50).

## Get Specific Analysis Result

`GET /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}` (`VIEW_INCIDENTS`)

Returns `200 OK` with `AnalysisResultResponse` containing:
- `summary` & `analysisStatus` (`HYPOTHESES_AVAILABLE` | `INSUFFICIENT_EVIDENCE`)
- `observations[]` (`description`, `evidenceIds`)
- `hypotheses[]` (`hypothesisId`, `title`, `description`, `confidence`, `supportingEvidenceIds`, `contradictingEvidenceIds`, `verificationSteps`, `limitations`)
- `recommendations[]` (`recommendationId`, `priority`, `category`, `action`, `expectedOutcome`, `preconditions`, `riskLevel`, `requiresHumanApproval`, `relatedHypothesisIds`, `evidenceIds`, `verificationAfterAction`)
- `missingEvidence[]`, `limitations[]`
- Provenance: `provider`, `modelName`, `promptVersion`, `contextHash`, `contextTruncated`, `createdAt`

## Get Registered Investigation Evidence

`GET /api/v1/projects/{projectId}/incidents/{incidentId}/analyses/{analysisId}/evidence` (`VIEW_INCIDENTS`)

Returns ordered `AnalysisEvidenceResponse[]` mapping every cited `evidenceIdentifier` (`E1`, `E2`, ...) back to `evidenceType`, `sourceResourceId`, `sanitizedSummary`, and `sourceTimestamp` for human verification.
