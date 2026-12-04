# Kafka Topic & Consumer Group Design

## 1. Topic Inventory

### Active Topics (Phase 05)

| Topic | Partitions | Dev RF | Cleanup Policy | Retention | Max Message Bytes | Purpose |
|---|---|---|---|---|---|---|
| `incidentiq.logs.ingested.v1` | 3 (config) | 1 (`3` prod) | `delete` | `7d` | 1 MiB | Newly persisted sanitized log ingestion events |
| `incidentiq.logs.ingested.v1.DLT` | 3 (matches source) | 1 (`3` prod) | `delete` | `14d` | 1 MiB | Non-retryable or retry-exhausted failure records |

### Planned Topics (Future Phases — Not Provisioned Yet)

| Topic | Future Purpose |
|---|---|
| `incidentiq.incidents.detected.v1` | Newly detected incidents |
| `incidentiq.incidents.updated.v1` | Incident lifecycle changes |
| `incidentiq.analysis.requested.v1` | AI investigation requests |
| `incidentiq.analysis.completed.v1` | Completed AI investigations |
| `incidentiq.notifications.requested.v1` | Notification requests |
| `incidentiq.notifications.completed.v1` | Notification delivery outcomes |

## 2. Partitioning & Consumer Groups

- **Partition Key**: `projectId:serviceId` via `PartitionKeyGenerator.forService`.
  - Guarantees per-service partition routing and spreads distinct services across partitions.
  - Trade-off: an extreme spike on one `serviceId` creates a hot partition; global cross-partition ordering is not guaranteed. Future incident detection (Phase 06) will tolerate delayed/out-of-order arrivals across retry windows.
- **Active Consumer Group**: `incidentiq-log-processing-v1` (Phase 05 lightweight projection consumer).
- **Planned Independent Consumer Groups**:
  - `incidentiq-incident-detection-v1` (Phase 06)
  - `incidentiq-ai-analysis-v1` (Phase 07+)
  - `incidentiq-notification-v1` (Phase 08+)
  Independent business workflows never share a consumer group so each workflow receives every relevant event.
