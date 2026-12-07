# Future AI Root Cause Analysis Contract (`ANALYSIS_REQUESTED` — Phase 08 Planned)

Phase 07 prepares deterministic module boundaries for Phase 08 AI/RAG root cause analysis without calling any external LLM or pgvector store.

## Prepared Java Query Interface

- **`IncidentAiContextQueryPort.getAiContext(projectId, incidentId, actingUserId)`** returns bounded, sanitized, credential-free `IncidentAiContext`:
  - Observed facts (`observedEvidence`, `detection` metrics & thresholds, `timeline`)
  - Strictly separated human hypotheses (`humanInvestigationSummary`, `humanSuspectedCause`, `humanNotes`)
  - `relatedIncidents` and `historicalResolutions` for RAG similarity lookup

## Planned `ANALYSIS_REQUESTED` v1 Envelope (Not Yet Emitted in Phase 07)

```json
{
  "eventId": "<event-uuid>",
  "eventType": "ANALYSIS_REQUESTED",
  "schemaVersion": 1,
  "source": "incidentiq.incident",
  "aggregateType": "INCIDENT",
  "aggregateId": "<incident-uuid>",
  "projectId": "<project-uuid>",
  "serviceId": "<service-uuid>",
  "environment": "PRODUCTION",
  "occurredAt": "<utc-timestamp>",
  "correlationId": "<correlation-id>",
  "payload": {
    "incidentId": "<incident-uuid>",
    "reference": "INC-000042",
    "trigger": "INCIDENT_CREATED",
    "evidenceCount": 8
  }
}
```

Per architecture policy, `ANALYSIS_REQUESTED` will only be enqueued once the Phase 08 `analysis` consumer is enabled.
