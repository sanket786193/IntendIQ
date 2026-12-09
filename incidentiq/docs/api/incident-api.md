# Incident REST API Reference

Base path: `/api/v1/projects/{projectId}/incidents` (requires RS256 Bearer JWT; service ingestion API keys are rejected with `401 Unauthorized`).

## Endpoints

| Method | Path | Permission | Purpose |
|---|---|---|---|
| `POST` | `/incidents` | `MANAGE_INCIDENTS` | Manual incident creation (supports `Idempotency-Key` header/body) |
| `GET` | `/incidents` | `VIEW_INCIDENTS` | Filterable search with page/cursor pagination |
| `GET` | `/incidents/statistics` | `VIEW_INCIDENTS` | Database-aggregated MTTD, MTTA, MTTR, distributions |
| `GET` | `/incidents/{incidentId}` | `VIEW_INCIDENTS` | Load incident detail projection |
| `PATCH` | `/incidents/{incidentId}` | `MANAGE_INCIDENTS` | Update descriptive fields only (rejects `status` mutations with `400`) |
| `POST` | `/incidents/{incidentId}/acknowledge` | `MANAGE_INCIDENTS` | Transition `OPEN -> ACKNOWLEDGED` (idempotent if already `ACKNOWLEDGED`) |
| `POST` | `/incidents/{incidentId}/assign` | `ASSIGN_INCIDENTS` (or `MANAGE_INCIDENTS` for self-assign) | Assign active project non-viewer member |
| `POST` | `/incidents/{incidentId}/unassign` | `ASSIGN_INCIDENTS` (or self) | Clear assignment |
| `GET` | `/incidents/{incidentId}/assignments` | `VIEW_INCIDENTS` | List assignment and unassignment audit history |
| `POST` | `/incidents/{incidentId}/investigate` | `MANAGE_INCIDENTS` | Transition to `INVESTIGATING` with optional summary/suspected cause |
| `POST` | `/incidents/{incidentId}/severity` | `MANAGE_INCIDENTS` | Change severity with mandatory reason (preserves `originalSeverity`) |
| `POST` | `/incidents/{incidentId}/mitigate` | `MANAGE_INCIDENTS` | Transition to `MITIGATED` with action summary |
| `POST` | `/incidents/{incidentId}/resolve` | `MANAGE_INCIDENTS` | Transition to `RESOLVED` creating cycle resolution record |
| `POST` | `/incidents/{incidentId}/reopen` | `MANAGE_INCIDENTS` | Transition `RESOLVED -> OPEN`, increment `reopenCount`, start new cycle |
| `GET` | `/incidents/{incidentId}/relationships` | `VIEW_INCIDENTS` | List `RELATED_TO` / `DUPLICATE_OF` links for incident |
| `POST` | `/incidents/{incidentId}/relationships` | `MANAGE_INCIDENTS` | Link `RELATED_TO` / `DUPLICATE_OF` |
| `POST` | `/incidents/{incidentId}/merge` | `MERGE_INCIDENTS` | Merge source incident into target (same project & environment) |

## Concurrency Control

Include `"expectedVersion": <long>` on mutation payloads. Stale versions return HTTP `409 Conflict` RFC 9457 `ProblemDetail`.

## Example Request & Response Contracts

### Example Incident Response (`GET /incidents/{incidentId}`)

```json
{
  "id": "b62f1a80-4e2f-4e4e-92c0-112233445566",
  "reference": "INC-000042",
  "projectId": "8f1d2e30-1111-4444-8888-abcdef123456",
  "serviceId": "3d2c1b0a-2222-4444-9999-fedcba654321",
  "serviceName": "Payment Service",
  "environment": "PRODUCTION",
  "title": "Payment Service — Repeated database or downstream connection failures",
  "source": "AUTOMATIC",
  "status": "INVESTIGATING",
  "severity": "HIGH",
  "originalSeverity": "HIGH",
  "assignedTo": { "id": "aa11bb22-3333-4444-5555-666677778888", "name": "John Doe" },
  "detection": {
    "ruleType": "ERROR_COUNT",
    "observedValue": 18,
    "threshold": 5,
    "windowSeconds": 60
  },
  "evidenceCount": 6,
  "reopenCount": 0,
  "version": 3
}
```

### Example Lifecycle Requests

- **Assign**: `{"assigneeUserId": "<uuid>", "reason": "Database infrastructure investigation", "expectedVersion": 1}`
- **Severity**: `{"severity": "CRITICAL", "reason": "Confirmed sustained payment failures", "expectedVersion": 2}`
- **Mitigate**: `{"summary": "Connection pool restarted and request failures reduced", "expectedVersion": 3}`
- **Resolve**: `{"summary": "Payment database connectivity restored", "rootCause": "Connections leaked", "rootCauseStatus": "CONFIRMED", "resolutionCategory": "CODE_FIX", "remediationActions": "Fixed connection release", "preventionRecommendations": "Add pool saturation alert", "followUpRequired": true, "expectedVersion": 4}`
- **Reopen**: `{"reason": "The same payment failure returned after resolution", "expectedVersion": 5}`
- **Merge**: `{"targetIncidentId": "<uuid>", "reason": "Both incidents represent the same verified failure", "expectedVersion": 0}`
