# Outbound `INCIDENT_DETECTED` Event Contract

Published atomically through `outbox_events` to topic `incidentiq.incidents.detected.v1` (partition key `projectId:serviceId`, `schemaVersion = 1`) once per newly created active detection episode:

```json
{
  "eventId": "f219e840-7d61-4d30-9f5b-8d5c2b913f7a",
  "eventType": "INCIDENT_DETECTED",
  "schemaVersion": 1,
  "source": "incidentiq.detection",
  "aggregateType": "DETECTION_EPISODE",
  "aggregateId": "<episode-uuid>",
  "projectId": "<project-uuid>",
  "serviceId": "<service-uuid>",
  "environment": "PRODUCTION",
  "occurredAt": "2026-12-04T12:00:05Z",
  "correlationId": "corr-p6-db-5",
  "payload": {
    "candidateId": "<candidate-uuid>",
    "episodeId": "<episode-uuid>",
    "ruleId": "<rule-uuid>",
    "ruleRevision": 1,
    "fingerprint": "<64-hex-sha256>",
    "severity": "HIGH",
    "ruleType": "ERROR_COUNT",
    "observedValue": 5.0,
    "threshold": 5.0,
    "windowSeconds": 60,
    "evidenceLogIds": ["<log-uuid-1>", "<log-uuid-2>"]
  }
}
```
