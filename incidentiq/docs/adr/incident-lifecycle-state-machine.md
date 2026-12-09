# ADR: Incident Lifecycle State Machine

## Context
Generic status PATCH APIs invite invalid transitions, lost updates, missing timelines, and authorization bypasses.

## Decision
Model lifecycle states (`OPEN`, `ACKNOWLEDGED`, `INVESTIGATING`, `MITIGATED`, `RESOLVED`, `MERGED`) using a dedicated pure-Java `IncidentTransitionPolicy` inside `incident.domain.state`, exposing explicit REST endpoints (`/acknowledge`, `/investigate`, `/mitigate`, `/resolve`, `/reopen`, `/merge`) instead of arbitrary status PATCH fields.

## Consequences
Every transition enforces role permissions, optimistic locking (`version`), atomic timeline creation, and Transactional Outbox emission.
