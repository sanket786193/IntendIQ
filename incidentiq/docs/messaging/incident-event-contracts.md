# Incident Lifecycle Kafka Event Contracts

## Inbound Topic Consumed

- **Topic**: `incidentiq.incidents.detected.v1`
- **Consumer Group**: `incidentiq-incident-management-v1`
- **DLT Topic**: `incidentiq.incidents.detected.v1.DLT`
- **Behavior when disabled (`incidentiq.incident.enabled=false`)**: Listener container is not started; pending events stay durably queued on Kafka until enabled and never get silently dropped.

## Outbound Topics Published via Transactional Outbox

- **`incidentiq.incidents.created.v1`**: `INCIDENT_CREATED` (from automatic Kafka creation or manual REST creation)
- **`incidentiq.incidents.updated.v1`**: `INCIDENT_ACKNOWLEDGED`, `INCIDENT_ASSIGNED`, `INCIDENT_UNASSIGNED`, `INCIDENT_INVESTIGATION_STARTED`, `INCIDENT_SEVERITY_CHANGED`, `INCIDENT_MITIGATED`, `INCIDENT_RESOLVED`, `INCIDENT_REOPENED`, `INCIDENT_MERGED`

All envelopes carry `schemaVersion = 1`, `aggregateType = "INCIDENT"`, `aggregateId = <incidentId>`, `causationId` / `correlationId`, and `EventEnvelope.IncidentLifecyclePayload` serialized without Jackson default typing. Outbox rows use `(aggregate_type, aggregate_id, event_type, event_sequence=<incident.version>)` so repeated transitions on one incident never conflict.
