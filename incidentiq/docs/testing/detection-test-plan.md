# Detection Test Plan (Phase 06)

- **Algorithm & Fingerprinting (`DetectionAlgorithmAndFingerprintTest`)**: Exact `(start, end]` window boundaries, duplicate request keys, zero-denominator/minimum-sample `ERROR_RATE`, negative latency rejection, critical vs plain error filtering, volatile ID normalization, over-normalization collision guard, severity multiplier escalation, rule validation.
- **Pipeline, Recovery & Simulation (`DetectionPipelineRecoveryAndSimulationTest`)**: Threshold triggering, candidate update deduplication, late exclusion metrics, measured healthy recovery vs ingestion silence, non-mutating simulation limits & isolation.
- **REST & Security (`DetectionWebSecuritySliceTest`)**: Bearer JWT requirement, API key rejection (`401`), `Location` header (`201`), RBAC (`403`/`404`).
- **End-to-End Kafka + PostgreSQL (`IncidentDetectionIntegrationTest`)**: Full pipeline from HTTP log ingestion -> Outbox -> Kafka `LOG_INGESTED` -> `KafkaDetectionLogConsumer` (`incidentiq-incident-detection-v1`) -> `detection_*` PostgreSQL tables -> Outbox -> Kafka `INCIDENT_DETECTED`, plus redelivery idempotency, late exclusion, simulation non-mutation, and rollback atomicity.
