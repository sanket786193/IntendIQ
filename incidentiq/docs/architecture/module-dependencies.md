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
   - `detection`: `DetectionManagementUseCase`, `DetectionQueryPort`, `ProcessDetectedLogEventUseCase`, `EvaluateDetectionRecoveryUseCase`, `DetectionEpisodeRecovered` (Spring application event)
   - `incident`: `IncidentManagementUseCase`, `IncidentCollaborationUseCase`, `ProcessDetectedIncidentUseCase`, `RecordIncidentDetectionRecoveryUseCase`, `IncidentAiContextQueryPort`
   - `analysis`: `RequestInvestigationUseCase`, `ExecuteInvestigationUseCase`, `AnalysisQueryAndFeedbackUseCase`, `ProjectAiManagementUseCase`, `IncidentToolQueryUseCase`
   - `rag`: `ManageKnowledgeUseCase`, `ExecuteIndexingUseCase`, `IndexHistoricalIncidentUseCase`, `SearchKnowledgeUseCase`
   - `notification`: `ProcessNotificationEventUseCase`, `ManageNotificationsUseCase`, `ExecuteNotificationDeliveryUseCase`, `RealtimeEventStreamUseCase`
   - `dashboard`: `GetDashboardMetricsUseCase`
3. **Kafka & Infrastructure Isolation**:
   - `..domain..` and `..application.port..` never depend on `org.springframework.kafka..`, `org.apache.kafka..`, `jakarta.servlet..`, or `org.springframework.ai..`.
   - `detection`, `incident`, `analysis`, `rag`, `notification`, and `dashboard` never import other modules' `infrastructure..` or `application.usecase..` internals.
   - Consumers (`KafkaLogIngestedConsumer`, `KafkaDetectionLogConsumer`, `KafkaIncidentDetectedConsumer`, `KafkaIncidentCreatedAnalysisConsumer`, `KafkaAnalysisRequestedConsumer`, `KafkaKnowledgeIndexingConsumer`, `KafkaHistoricalIncidentConsumer`, `KafkaNotificationConsumer`) delegate strictly to application services.
   - `analysis` never depends on `rag` (`analysis` defines `HistoricalContextPort` which `rag`'s `@Primary` `RagHistoricalContextAdapter` implements).
4. **Zero Module Cycles**: Enforced via ArchUnit in [ArchitectureFitnessTest.java](file:///C:/Second-Project/incidentiq/incidentiq/src/test/java/com/incidentiq/architecture/ArchitectureFitnessTest.java). Notably, `incident` listens to `detection`'s `DetectionEpisodeRecovered` event rather than `detection` importing `incident`, keeping the module graph strictly acyclic.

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

    Incident["incident"] -->|"ProjectAccessPort"| Project
    Incident -->|"ServiceDirectoryPort"| Service
    Incident -->|"UserLookupPort"| User
    Incident -->|"LogHistoryQueryPort"| Ingestion
    Incident -->|"DetectionQueryPort / DetectionEpisodeRecovered"| Detection
    Incident -->|"EnqueueOutboxEventUseCase / ConsumerReceipt"| Messaging
    Incident -->|"RecordResourceAuditUseCase"| Audit

    Analysis["analysis (Phase 08)"] -->|"ProjectAccessPort"| Project
    Analysis -->|"ServiceDirectoryPort"| Service
    Analysis -->|"LogHistoryQueryPort"| Ingestion
    Analysis -->|"DetectionQueryPort"| Detection
    Analysis -->|"IncidentAiContextQueryPort / INCIDENT_CREATED"| Incident
    Analysis -->|"EnqueueOutboxEventUseCase / ConsumerReceipt"| Messaging
    Analysis -->|"RecordResourceAuditUseCase"| Audit

    Rag["rag (Phase 09)"] -->|"ProjectAccessPort"| Project
    Rag -->|"ServiceDirectoryPort"| Service
    Rag -->|"IncidentAiContextQueryPort / INCIDENT_RESOLVED"| Incident
    Rag -->|"Implements HistoricalContextPort"| Analysis
    Rag -->|"EnqueueOutboxEventUseCase / ConsumerReceipt"| Messaging
    Rag -->|"RecordResourceAuditUseCase"| Audit

    Notification["notification (Phase 10)"] -->|"ProjectAccessPort"| Project
    Notification -->|"UserLookupPort"| User
    Notification -->|"EnqueueOutboxEventUseCase / ConsumerReceipt"| Messaging
    Notification -->|"RecordResourceAuditUseCase"| Audit

    Dashboard["dashboard (Phase 10)"] -->|"ProjectAccessPort"| Project
    Dashboard -->|"IncidentManagementUseCase"| Incident
    Dashboard -->|"ProjectAiManagementUseCase"| Analysis
    Dashboard -->|"ManageKnowledgeUseCase"| Rag
```
