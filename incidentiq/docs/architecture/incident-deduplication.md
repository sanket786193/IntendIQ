# Incident Deduplication & Idempotency

## Multi-Layer Guarantees

IncidentIQ explicitly separates **transport-level Kafka delivery deduplication**, **manual submission retry idempotency**, and **business-level incident episode deduplication**:

1. **Kafka Event Idempotency (`consumer_receipts`)**:
   - Consumer group `incidentiq-incident-management-v1` inserts `(consumer_name, event_id)` inside the same PostgreSQL transaction as incident creation.
   - Duplicate redeliveries with the same `eventId` return `ProcessingOutcome.DUPLICATE_EVENT` without creating duplicate incidents, timeline entries, or outbox events.

2. **Automatic Incident Episode Deduplication (`incidents` & `incident_detection_links`)**:
   - Partial unique index `uq_incidents_primary_episode ON incidents (primary_detection_episode_id) WHERE primary_detection_episode_id IS NOT NULL` guarantees at most one automatically created incident per detection episode even if distinct Kafka events arrive concurrently.
   - `uq_incident_detection_links_episode UNIQUE (detection_episode_id)` enforces across the entire platform that every detection episode belongs to at most one incident.

3. **Manual Submission Retry Idempotency**:
   - `POST /api/v1/projects/{projectId}/incidents` accepts an optional `Idempotency-Key` header (or body `idempotencyKey`), backed by `uq_incidents_manual_idempotency ON incidents (project_id, manual_idempotency_key)`.

## Cross-Rule Correlation & Future Automated Merging

In Phase 07, unrelated detections from distinct episodes are never auto-merged solely on matching fingerprints or across projects/environments. Responders or maintainers may explicitly link (`RELATED_TO`, `DUPLICATE_OF`) or merge compatible same-project, same-environment incidents (`POST /merge`). Future phases may introduce correlation scoring to suggest candidate duplicate links without unsafe auto-closure.
