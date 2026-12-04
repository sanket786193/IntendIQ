# IncidentIQ Module Dependencies & Boundary Rules

## 1. Dependency Rules

1. **No Cross-Module Persistence Coupling**: Modules never import another module's JPA `@Entity`, Spring Data `Repository`, or internal JDBC persistence adapters.
2. **Typed ID & Port Contracts**: Cross-module calls use public inbound ports only:
   - `user`: `UserLookupPort`, `UserAccountManagementPort`
   - `audit`: `RecordAuthAuditUseCase`, `RecordResourceAuditUseCase`, `QueryProjectAuditUseCase`
   - `project`: `ProjectAccessPort`
   - `service`: `VerifyServiceCredentialUseCase`, `ServiceDirectoryPort`
   - `ingestion`: `LogHistoryQueryPort`
   - `messaging`: `EnqueueOutboxEventUseCase`, `ReplayFailedEventUseCase`, `ConsumerReceiptRepositoryPort`
   - `detection`: `DetectionManagementUseCase`, `ProcessDetectedLogEventUseCase`, `EvaluateDetectionRecoveryUseCase`
3. **Kafka & Infrastructure Isolation**:
   - `..domain..` and `..application.port..` never depend on `org.springframework.kafka..` or `org.apache.kafka..`.
   - `detection` never imports `ingestion.infrastructure..`, `project.infrastructure..`, `service.infrastructure..`, or `messaging.infrastructure..`.
   - Consumers (`KafkaLogIngestedConsumer`, `KafkaDetectionLogConsumer`) delegate strictly to application services.
4. **Zero Module Cycles**: Enforced via ArchUnit in [ArchitectureFitnessTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java).

---

## 2. Current & Planned Module Dependency Graph

```mermaid
flowchart TD
    Auth["auth"] -->|"UserAccountManagementPort"| User["user"]
    Auth -->|"RecordAuthAuditUseCase"| Audit["audit"]
    Security["security"] -->|"VerifyServiceCredentialUseCase"| Service["service"]
    Security -->|"RecordAuthAuditUseCase"| Audit

    Project["project"] -->|"UserLookupPort"| User
    Project -->|"RecordResourceAuditUseCase"| Audit

    Service -->|"ProjectAccessPort"| Project
    Service -->|"RecordResourceAuditUseCase"| Audit

    Ingestion["ingestion"] -->|"ProjectAccessPort"| Project
    Ingestion -->|"ServiceDirectoryPort"| Service
    Ingestion -->|"EnqueueOutboxEventUseCase"| Messaging["messaging"]

    Detection["detection"] -->|"ProjectAccessPort"| Project
    Detection -->|"ServiceDirectoryPort"| Service
    Detection -->|"LogHistoryQueryPort"| Ingestion
    Detection -->|"EnqueueOutboxEventUseCase / ConsumerReceipt"| Messaging
    Detection -->|"RecordResourceAuditUseCase"| Audit

    Incident["incident (Phase 07 Planned)"] -.->|"INCIDENT_DETECTED"| Messaging
```
