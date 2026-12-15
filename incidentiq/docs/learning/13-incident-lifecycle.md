# 13 incident lifecycle

[Contents](README.md) · [14 spring ai mastery](14-spring-ai-mastery.md) →

An automatic case starts with a validated episode. Manual creation checks project access, service state and optional idempotency key. [Incident](../../src/main/java/com/incidentiq/incident/domain/model/Incident.java) guards domain changes. Assignment is orthogonal to status. Acknowledgment can populate an empty assignee. See [IncidentLifecycleService](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentLifecycleService.java) for coordination and [IncidentCollaborationService](../../src/main/java/com/incidentiq/incident/application/usecase/IncidentCollaborationService.java) for responder contributions.

```mermaid
stateDiagram-v2
    [*] --> OPEN
    OPEN --> ACKNOWLEDGED
    OPEN --> INVESTIGATING
    OPEN --> RESOLVED
    OPEN --> MERGED
    ACKNOWLEDGED --> INVESTIGATING
    ACKNOWLEDGED --> MITIGATED
    ACKNOWLEDGED --> RESOLVED
    ACKNOWLEDGED --> MERGED
    INVESTIGATING --> MITIGATED
    INVESTIGATING --> RESOLVED
    INVESTIGATING --> MERGED
    MITIGATED --> INVESTIGATING
    MITIGATED --> RESOLVED
    MITIGATED --> MERGED
    RESOLVED --> OPEN: explicit reopen
    MERGED --> [*]
```

[IncidentTransitionPolicy](../../src/main/java/com/incidentiq/incident/domain/state/IncidentTransitionPolicy.java) specifies allowed edges. Operation-specific guards still apply. Acknowledge twice can be a no-op. Use timeline entries for chronology, evidence for supporting observations, cycles for renewed response and postmortems for lessons. Recovery updates detection information separately via [DetectionEpisodeRecoveryEventListener](../../src/main/java/com/incidentiq/incident/infrastructure/messaging/DetectionEpisodeRecoveryEventListener.java). Operators can keep investigating while metrics recover.



[JdbcIncidentRepositoryAdapter](../../src/main/java/com/incidentiq/incident/infrastructure/persistence/adapter/JdbcIncidentRepositoryAdapter.java)

```java
version = version + 1
AND version = ?
INSERT INTO incident_response_cycles (
AVG(EXTRACT(EPOCH FROM (created_at - first_observed_at)))
FILTER (WHERE source = 'AUTOMATIC' AND status <> 'MERGED' AND first_observed_at IS NOT NULL AND created_at >= first_observed_at) AS avg_mttd
AVG(EXTRACT(EPOCH FROM (c.acknowledged_at - c.opened_at)))
FILTER (WHERE c.acknowledged_at IS NOT NULL AND c.acknowledged_at >= c.opened_at) AS avg_mtta,
AVG(EXTRACT(EPOCH FROM (c.resolved_at - c.opened_at)))
FILTER (WHERE c.resolved_at IS NOT NULL AND c.resolved_at >= c.opened_at) AS avg_mttr,
AVG(EXTRACT(EPOCH FROM (c.mitigated_at - c.opened_at)))
toNullableDouble(summary.get("avg_mttd")),
toNullableDouble(cycleStats.get("avg_mtta")),
toNullableDouble(cycleStats.get("avg_mttr")),
```

First observed 09:00, created 09:03, acknowledged 09:05, resolved 09:23 yields detection 3 minutes, acknowledgment 2 and resolution 20 for a cycle opened at creation. MTTD averages qualifying automatic nonmerged cases. MTTA and MTTR use eligible cycles, excluding missing or negative intervals. Unresolved cases therefore need a separate age view.
