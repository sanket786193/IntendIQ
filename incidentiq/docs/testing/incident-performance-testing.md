# Incident Management Performance Testing Plan

## Engineering Targets (Not Yet Executed Live)

- Incident detail API (`GET /incidents/{incidentId}`): p95 < 200 ms under local benchmark load.
- Automatic incident creation latency: < 2 s from `INCIDENT_DETECTED` consumption under healthy Postgres + Kafka.
- Concurrent duplicate delivery: 0 duplicate incidents created under parallel workers.
- Optimistic version locking: 0 lost transitions under concurrent mutations.

## Reproducible Local Setup

1. Start Postgres 16 + Kafka KRaft: `docker compose up -d`
2. Start IncidentIQ (`dev` profile) and provision a project + service + credential + defaults rule (`POST /detection-rules/defaults`).
3. Measure concurrent automatic creation & list/detail/statistics queries with `k6` or `examples/log-generator/LogGenerator.java --mode=phase7-demo`.

## Actual Measurement Status

Live PostgreSQL + Kafka runtime benchmarks are **BLOCKED** in this workspace because Docker Desktop daemon is offline.
