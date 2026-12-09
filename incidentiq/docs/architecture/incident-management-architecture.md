# Incident Management Architecture (Phase 07)

## Overview

Phase 07 implements **Incident Lifecycle Management** inside the `com.incidentiq.incident` module, preserving IncidentIQ's Modular Monolith, Hexagonal Architecture (Ports & Adapters), Domain-Driven Design, and Transactional Outbox messaging architecture.

## End-to-End Processing Flow

```mermaid
flowchart TD
    DET["Detection Engine"] -->|"Transactional Outbox"| KAFKA_IN["Kafka: incidentiq.incidents.detected.v1"]
    KAFKA_IN --> CONS["KafkaIncidentDetectedConsumer (incidentiq-incident-management-v1)"]
    CONS --> VAL["Envelope Size, Type & Schema Validation"]
    VAL --> UC["AutomaticIncidentCreationService"]
    UC --> AGG["Incident Domain Aggregate + IncidentTransitionPolicy"]
    AGG --> PORT["IncidentRepositoryPort & Collaborator Ports"]
    PORT --> TX["PostgreSQL Transaction (V7 Schema)"]
    TX --> T1["incidents & incident_detection_links"]
    TX --> T2["incident_response_cycles & incident_evidence"]
    TX --> T3["incident_timeline & consumer_receipts"]
    TX --> T4["outbox_events (INCIDENT_CREATED / UPDATED)"]
    T4 --> PUB["Kafka Topics: incidents.created.v1 / incidents.updated.v1"]
    PUB --> FUT["Future Phase 08 AI Analysis & Notification Modules"]
```

## Module Structure

- **`com.incidentiq.incident.domain`**: Pure Java aggregate (`Incident`), value objects (`IncidentId`, enums), `IncidentTransitionPolicy`, `IncidentTextSanitizer`, `IncidentTitleGenerator`, typed domain exceptions, and domain events.
- **`com.incidentiq.incident.application`**: Inbound/outbound ports (`IncidentManagementUseCase`, `IncidentCollaborationUseCase`, `ProcessDetectedIncidentUseCase`, `IncidentAiContextQueryPort`), application services (`AutomaticIncidentCreationService`, `IncidentLifecycleService`, `IncidentCollaborationService`, `IncidentSupportHelper`), and cursor codec.
- **`com.incidentiq.incident.infrastructure`**: Parameterized JDBC repository adapters, Kafka listener (`KafkaIncidentDetectedConsumer`), Spring domain recovery listener (`DetectionEpisodeRecoveryEventListener`), outbox publisher adapter (`OutboxIncidentEventPublisherAdapter`), REST controllers (`IncidentController`, `IncidentCollaborationController`), Micrometer metrics adapter, and `IncidentProperties`.

## Key Sequence & Lifecycle Flows

### Automatic Incident Creation Flow

```mermaid
sequenceDiagram
    participant K as Kafka (incidents.detected.v1)
    participant C as KafkaIncidentDetectedConsumer
    participant S as AutomaticIncidentCreationService
    participant DB as PostgreSQL (TX)
    participant O as outbox_events

    K->>C: Deliver INCIDENT_DETECTED envelope
    C->>C: Validate size, schemaVersion=1, eventType
    C->>S: process(input, topic, partition, offset)
    S->>DB: INSERT consumer_receipts ON CONFLICT DO NOTHING
    S->>DB: INSERT incidents ON CONFLICT (primary_detection_episode_id) DO NOTHING
    S->>DB: Insert detection_link, cycle #1, sanitized evidence, timeline
    S->>O: Enqueue INCIDENT_CREATED (Propagation.MANDATORY)
    DB-->>S: Commit transaction
    C->>K: Manual immediate offset acknowledgment
```

### Manual Incident Creation Flow

```mermaid
sequenceDiagram
    participant U as Authorized Responder
    participant W as IncidentController
    participant S as IncidentLifecycleService
    participant DB as PostgreSQL (TX)

    U->>W: POST /incidents (+ optional Idempotency-Key)
    W->>S: createManualIncident(cmd)
    S->>S: ProjectAccessPort.requireAccess(MANAGE_INCIDENTS) & ServiceDirectoryPort check
    S->>DB: Check manual_idempotency_key; nextIncidentReference()
    S->>DB: Insert MANUAL OPEN incident, cycle #1, evidence, timeline, INCIDENT_CREATED outbox
    DB-->>W: Return 201 Created (IncidentResponse)
```

### Acknowledgment, Assignment, Resolution & Reopening Flows

```mermaid
sequenceDiagram
    participant R as Responder / Maintainer
    participant S as IncidentLifecycleService
    participant DB as PostgreSQL (TX)

    R->>S: POST /acknowledge (expectedVersion)
    S->>DB: OPEN -> ACKNOWLEDGED + auto-assign if unassigned + update cycle #1 acknowledged_at + INCIDENT_ACKNOWLEDGED outbox
    R->>S: POST /assign (assigneeUserId)
    S->>S: Verify UserStatus.ACTIVE + same-project non-VIEWER role
    S->>DB: Update assigned_to + incident_assignments + timeline + INCIDENT_ASSIGNED outbox
    R->>S: POST /resolve (summary, rootCauseStatus, category)
    S->>DB: Validate transition -> RESOLVED + update cycle resolved_at + insert incident_resolutions + INCIDENT_RESOLVED outbox
    R->>S: POST /reopen (reason)
    S->>DB: RESOLVED -> OPEN + increment reopenCount + insert new cycle #2 (preserves cycle #1 & resolutions) + INCIDENT_REOPENED outbox
```

## Key Architectural Guarantees

1. **Detection Recovery Separation**: `DetectionEpisodeRecovered` updates detection-recovery indicators and appends an informational timeline entry without silently closing open human incidents. Automatically recurring new episodes create new incidents by default unless manually linked or merged.
2. **Optimistic Concurrency & Deadlock-Free Merging**: Updates enforce `WHERE id = ? AND project_id = ? AND version = ? RETURNING version`; merges acquire `FOR UPDATE` row locks in deterministic ascending UUID order.
3. **XSS & Credential Defense-in-Depth**: All human-entered notes, titles, summaries, and evidence snapshots pass through `IncidentTextSanitizer` before persistence.
