# Incident Management Database Schema (Flyway V7)

Implemented in [V7__init_incident_management_schema.sql](../../src/main/resources/db/migration/V7__init_incident_management_schema.sql).

## Entity Relationship Diagram

```mermaid
erDiagram
    projects ||--o{ incidents : owns
    monitored_services ||--o{ incidents : targets
    projects ||--|| incident_reference_counters : sequences
    incidents ||--o{ incident_detection_links : associates
    detection_candidates ||--o{ incident_detection_links : sourced_from
    incidents ||--o{ incident_assignments : records
    incidents ||--o{ incident_timeline : chronicles
    incidents ||--o{ incident_comments : hosts
    incidents ||--o{ incident_evidence : attaches
    incidents ||--o{ incident_response_cycles : tracks
    incident_response_cycles ||--o{ incident_resolutions : produces
    incidents ||--o| incident_postmortems : documents
    incidents ||--o{ incident_relationships : relates
```

## Key Concurrency & Integrity Constraints

- **`incident_reference_counters`**: Atomic `INSERT ... ON CONFLICT DO UPDATE SET next_number = next_number + 1 RETURNING next_number - 1` generates per-project monotonic `INC-XXXXXX` identifiers without `SELECT MAX + 1` race conditions.
- **`outbox_events` (`event_sequence`)**: Extended cleanly in V7 (`uq_outbox_aggregate_event_seq`) so multiple transitions on the same `INCIDENT` aggregate (e.g., repeated assignments or reopens) enqueue distinct outbox records keyed by aggregate `version`, while single-emission events (`event_sequence = 0`) keep idempotent conflict suppression.
- **Unique Episode Guarantee**: Both `uq_incidents_primary_episode` and `uq_incident_detection_links_episode` guarantee 1 episode -> at most 1 incident.
- **Merge Referential Safety**: Self-merges (`chk_incidents_no_self_merge`) and self-relationships (`chk_incident_relationships_not_self`) are rejected at the database layer.
