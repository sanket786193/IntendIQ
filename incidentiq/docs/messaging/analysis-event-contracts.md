# Analysis Event Contracts (`V8` / Phase 08)

All analysis events use `EventEnvelope<T>` (`schemaVersion = 1`) routed via `outbox_events` (`aggregate_type = 'INVESTIGATION'`, `source = 'incidentiq.analysis'`, partition key `projectId:incidentId`).

## Topics

| Config Key | Topic Name | Purpose |
| --- | --- | --- |
| `incidentiq.messaging.topics.incidents-created` | `incidentiq.incidents.created.v1` | Inbound trigger consumed by `KafkaIncidentCreatedAnalysisConsumer` |
| `incidentiq.messaging.topics.analysis-requested` | `incidentiq.analysis.requested.v1` | Emitted when a job is queued (`AUTOMATIC` or `MANUAL`) to nudge bounded worker execution |
| `incidentiq.messaging.topics.analysis-requested-dlt` | `incidentiq.analysis.requested.v1.DLT` | Sanitized Dead Letter Topic after non-retryable messaging failures |
| `incidentiq.messaging.topics.analysis-completed` | `incidentiq.analysis.completed.v1` | Emitted in TX-C once `AiResponseValidator` passes and `incident_analyses` commits |
| `incidentiq.messaging.topics.analysis-failed` | `incidentiq.analysis.failed.v1` | Emitted in TX-C when a job enters terminal `FAILED` |

## Payloads (`EventEnvelope`)

- **`AnalysisRequestedPayload`**: `jobId`, `incidentId`, `projectId`, `serviceId`, `environment`, `triggerType`, `investigationType`, `provider`, `modelName`, `promptVersion`.
- **`AnalysisCompletedPayload`**: `analysisId`, `jobId`, `incidentId`, `projectId`, `serviceId`, `environment`, `status`, `analysisStatus`, `hypothesisCount`, `provider`, `modelName`, `promptVersion`, `jobVersion`.
- **`AnalysisFailedPayload`**: `jobId`, `incidentId`, `projectId`, `serviceId`, `environment`, `failureCode`, `attemptCount`, `provider`, `modelName`, `promptVersion`, `jobVersion`.

All payloads exclude prompts, stack traces, raw logs, and API keys to maintain compact, non-sensitive event streams.
