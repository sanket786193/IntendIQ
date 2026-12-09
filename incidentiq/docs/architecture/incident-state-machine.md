# Incident Lifecycle State Machine

## States and Transition Policy

`IncidentTransitionPolicy` governs all incident lifecycle transitions inside the domain layer. Generic `PATCH /incidents/{incidentId}` requests can only update descriptive fields (`title`, `description`, `investigationSummary`, `suspectedCause`) and are rejected if attempting arbitrary status changes.

```mermaid
stateDiagram-v2
    [*] --> OPEN: Automatic or Manual Creation
    OPEN --> ACKNOWLEDGED: POST /acknowledge
    OPEN --> INVESTIGATING: POST /investigate
    OPEN --> RESOLVED: POST /resolve
    OPEN --> MERGED: POST /merge

    ACKNOWLEDGED --> INVESTIGATING: POST /investigate
    ACKNOWLEDGED --> MITIGATED: POST /mitigate
    ACKNOWLEDGED --> RESOLVED: POST /resolve
    ACKNOWLEDGED --> MERGED: POST /merge

    INVESTIGATING --> MITIGATED: POST /mitigate
    INVESTIGATING --> RESOLVED: POST /resolve
    INVESTIGATING --> MERGED: POST /merge

    MITIGATED --> INVESTIGATING: POST /investigate
    MITIGATED --> RESOLVED: POST /resolve
    MITIGATED --> MERGED: POST /merge

    RESOLVED --> OPEN: POST /reopen (increments reopenCount + new response cycle)
    MERGED --> [*]: Terminal State
```

## Policy Rules

- **Idempotent Acknowledgment**: Calling `POST /acknowledge` repeatedly when an incident is already `ACKNOWLEDGED` returns `200 OK` without duplicating timeline entries or outbox events. Unassigned `OPEN` incidents are automatically assigned to the acknowledging responder; existing assignments are preserved and never silently overwritten.
- **Explicit Reopening**: Only `RESOLVED` incidents may transition back to `OPEN` via `POST /reopen` with a mandatory `reason`. Historical `incident_response_cycles` and `incident_resolutions` records are retained verbatim and a new cycle (`cycle_number = reopenCount + 1`) begins.
- **Concurrence Protection**: Every transition checks optional `expectedVersion` and atomically increments `version = version + 1` in PostgreSQL, throwing `IncidentVersionConflictException` (HTTP `409 Conflict`) on stale updates.
