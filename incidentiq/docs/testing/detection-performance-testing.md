# Detection Performance Testing & Resource Bounds

- **Proposed Targets (Unmeasured Without Live Docker)**: `500–1,000` events/sec, `< 2s` detection latency under healthy workload, zero duplicate active candidates under concurrency.
- **Built-In Bounds**: `max-rules-per-project=50`, `max-active-groups-per-rule=1000`, `max-evidence-per-candidate=20`, `observation-retention=2h` bounded-batch cleanup (`1000` rows/batch).
- **Status**: **`BLOCKED`** — live throughput benchmarks against PostgreSQL + Kafka KRaft require Docker Desktop daemon.
