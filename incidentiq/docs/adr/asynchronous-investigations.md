# ADR — Durable Asynchronous Investigation Pipeline Without Long DB Transactions

## Status
Accepted (Phase 08)

## Context
LLM inference calls routinely take 2–30 seconds and may fail transiently. Holding PostgreSQL transactions or blocking HTTP/Kafka consumer threads during LLM calls would exhaust HikariCP connection pools and stall partition consumption.

## Decision
Persist `InvestigationJob` rows (`QUEUED`) and `ANALYSIS_REQUESTED` outbox events atomically, dispatch worker execution onto bounded executor threads (`analysisWorkerExecutor`) backed by `BoundedInvestigationWorkerScheduler` lease recovery (`FOR UPDATE SKIP LOCKED`), and split execution into Transaction B (claim lease), External Phase (context build + LLM call + validation with zero DB write lock), and Transaction C (lease-verified persistence + `ANALYSIS_COMPLETED`/`ANALYSIS_FAILED` outbox emission).
