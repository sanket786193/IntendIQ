# ADR: Kafka Partitioning & Consumer Group Strategy

## Status
Accepted (Phase 05)

## Decision
- Compute partition key as `projectId + ":" + serviceId` (`PartitionKeyGenerator`).
- Provision 3 partitions for `incidentiq.logs.ingested.v1` and 3 partitions for `incidentiq.logs.ingested.v1.DLT` locally (with configurable `concurrency=3` matching partitions).
- Isolate independent downstream modules into dedicated consumer groups (`incidentiq-log-processing-v1` now; `incidentiq-incident-detection-v1`, `incidentiq-ai-analysis-v1` later).

## Trade-offs & Hot-Partition Risk
- All logs for one noisy monitored service hash to a single partition, bounding per-service throughput to one consumer thread and risking a hot partition under extreme single-service bursts.
- Future scaling can increase partition count or shard noisy services with a bounded sub-shard suffix (e.g. `projectId:serviceId:bucket`) when strict per-service ordering is not needed.
