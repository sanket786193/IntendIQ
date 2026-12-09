# ADR: Cycle-Based Incident Response Metrics (Response Cycles)

## Context
Overwriting `acknowledged_at`, `mitigated_at`, and `resolved_at` on reopen destroys historical MTTA/MTTR accuracy and resolution history.

## Decision
Maintain an immutable `incident_response_cycles` row per response cycle (`cycle_number = reopenCount + 1`) alongside separate `incident_resolutions` records linked to `response_cycle_id`.

## Consequences
MTTA and MTTR remain accurate across multiple reopen cycles while preserving every historical resolution attempt.
