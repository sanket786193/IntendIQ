# Phase 08 — AI-Powered Root Cause Analysis Architecture

## Overview

The `analysis` module (`com.incidentiq.analysis`) provides asynchronous, bounded, evidence-grounded root cause analysis (RCA) and remediation suggestions for production incidents using **Spring AI 2.1.0**.

### Core Architectural Guarantees

1. **Non-Blocking Request & Kafka Paths**: `KafkaIncidentCreatedAnalysisConsumer` and `POST /analyses` persist a durable `InvestigationJob` (`QUEUED`) and emit an `ANALYSIS_REQUESTED` transactional outbox event — LLM API calls never run on HTTP request threads or Kafka listener threads.
2. **Three-Phase Execution Without Long Database Transactions**:
   - **Transaction B (Claim)**: `claimPendingBatch` / `claimSpecificJob` atomically moves `QUEUED`/`RETRY_SCHEDULED` -> `RUNNING` with a unique `claim_token` + `claimed_until` lease and inserts an `InvestigationAttempt` (`RUNNING`), then commits immediately.
   - **External Phase (No DB Write Lock Held)**: Builds a sanitized, token-budgeted `InvestigationContext`, renders versioned prompts, invokes the selected `LlmProviderPort` adapter under `ProviderResilienceGuard`, validates output through the 9-stage `AiResponseValidator` (with at most 1 bounded repair pass), and records token usage.
   - **Transaction C (Commit Result / Retry / Failure)**: Verifies the optimistic `version` and `claim_token`, persists `analysis_evidence`, `incident_analyses`, `analysis_usage`, updates `investigation_jobs` / `investigation_attempts`, and emits `ANALYSIS_COMPLETED` or `ANALYSIS_FAILED` to `outbox_events`.
3. **Hexagonal Isolation**: Domain (`com.incidentiq.analysis.domain`) and inbound/outbound ports (`com.incidentiq.analysis.application.port`) have zero dependencies on Spring AI, Apache Kafka, or Servlet APIs, verified by `ArchitectureFitnessTest`.
4. **Advisory Safety & Human Control**: Recommendations are strictly advisory; all production mutations default `requiresHumanApproval = true` and destructive shell/SQL commands (`rm -rf`, `kubectl delete`, `drop table`, `truncate table`, `sudo`, `curl ... | sh`) are rejected by `AiResponseValidator`.
5. **Phase 09 Boundary Ready**: `HistoricalContextPort` is defined cleanly and backed by `NoOpHistoricalContextAdapter`, keeping vector embeddings / pgvector RAG out of Phase 08 scope while allowing seamless Phase 09 substitution.

## End-to-End Execution Flow

```mermaid
flowchart LR
    IC["INCIDENT_CREATED\n(Kafka)"] --> KIC["KafkaIncidentCreatedAnalysisConsumer"]
    API["POST /analyses\n(Manual Trigger)"] --> SCHED["InvestigationSchedulingService"]
    KIC --> SCHED
    SCHED -->|"INSERT investigation_jobs + outbox"| OBX["Transactional Outbox\n(ANALYSIS_REQUESTED)"]
    OBX --> KAR["KafkaAnalysisRequestedConsumer"]
    SCH["BoundedInvestigationWorkerScheduler\n(Lease Recovery + Poll)"] --> EXEC["InvestigationExecutionService"]
    KAR -->|"analysisWorkerExecutor"| EXEC
    EXEC -->|"TX-B Claim + Lease"| PG[(PostgreSQL V8)]
    EXEC -->|"Sanitized Bounded Context"| CTX["IncidentContextBuilder"]
    CTX -->|"ProviderResilienceGuard"| LLM["LlmProviderPort\n(OpenAI / Ollama / Test)"]
    LLM -->|"StructuredAiOutput + 1 Repair Pass"| VAL["AiResponseValidator\n(9 Stages)"]
    VAL -->|"TX-C Persist + Outbox"| PG
```
