# Rule Simulation API

- **Endpoint**: `POST /api/v1/projects/{projectId}/detection-rules/{ruleId}/simulate`
- **Permission**: `OWNER`, `MAINTAINER`
- **Limits**: `endTime - startTime <= 1h` (`simulation.max-duration`), `maximumEvents <= 10000` (`simulation.max-events`).
- **Behavior**: Reads bounded historical logs via `LogHistoryQueryPort`, evaluates them using isolated `BoundedWindowBuffer` instances and live strategies, sets `truncated=true` if capped, and **never** mutates live `detection_states`, `detection_candidates`, or `outbox_events`. Note that simulation processes logs in persisted `occurred_at` order rather than reproducing live out-of-order Kafka arrival lateness.
