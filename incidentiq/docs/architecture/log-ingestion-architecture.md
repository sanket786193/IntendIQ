# Log Ingestion Architecture (Phase 04)

## 1. Architectural Overview

The `ingestion` module follows **Hexagonal Architecture (Ports and Adapters)** inside the IncidentIQ **Modular Monolith**. It decouples machine-to-machine high-throughput write paths (`POST /api/v1/logs/ingest`, `POST /api/v1/logs/ingest/batch`) from human-facing log search and detail queries (`GET /api/v1/projects/{projectId}/logs`, `/logs/{logId}`, `/services/{serviceId}/logs`), while keeping external systems (Kafka, Redis, OpenSearch) deferred until later phases.

### Layer Breakdown

- **Domain Layer (`com.incidentiq.ingestion.domain`)** — Pure Java 21 with zero framework dependencies:
  - **Value Objects & Entity**: `EventId`, `LogLevel`, `TraceId`, `SpanId`, `CorrelationId`, `LogAttributes`, `LogEvent`, `LogEventIngested`.
  - **Pipeline Services**: `LogValidationChain`, `LogNormalizer`, `LogSanitizer`, `LogSanitizationPolicy`, `LogContentFingerprinter`, `LogEventFactory`.
- **Application Layer (`com.incidentiq.ingestion.application`)**:
  - **Inbound Ports**: `IngestLogUseCase`, `IngestBatchLogsUseCase`, `SearchLogsUseCase`, `GetLogUseCase`.
  - **Outbound Ports**: `LogEventRepositoryPort`, `LogSearchPort`, `IngestionRateLimiterPort`, `LogIngestionMetricsPort`, `IngestionEventPublisherPort`, `IngestionConfigPort`.
  - **Services**: `LogIngestionService`, `LogQueryService`, `LogCursorCodec`.
- **Infrastructure Layer (`com.incidentiq.ingestion.infrastructure`)**:
  - **Web**: `IngestionPayloadSizeFilter`, `LogIngestionController`, `LogQueryController`, request/response DTOs.
  - **Persistence (Spring JDBC)**: `JdbcLogEventRepositoryAdapter`, `JdbcLogSearchAdapter` backed by PostgreSQL + Flyway `V4`.
  - **Observability & Operations**: `MicrometerLogIngestionMetricsAdapter`, `InMemoryIngestionRateLimiter`, `LogRetentionService`, `LogRetentionScheduler`, `SpringIngestionEventPublisherAdapter`.

## 2. End-to-End Ingestion Sequence

```mermaid
sequenceDiagram
    participant Client as Service Shipper
    participant SizeFilter as IngestionPayloadSizeFilter
    participant ApiKeyFilter as ServiceApiKeyAuthenticationFilter
    participant Verify as VerifyServiceCredentialUseCase
    participant Service as LogIngestionService
    participant DB as PostgreSQL (log_events)

    Client->>SizeFilter: POST /api/v1/logs/ingest(/batch) + X-IncidentIQ-API-Key
    SizeFilter-->>Client: 413 if > maxPayloadBytes (before Jackson)
    SizeFilter->>ApiKeyFilter: Bounded HttpServletRequest
    ApiKeyFilter->>Verify: verify(rawApiKey)
    Verify-->>ApiKeyFilter: VerifiedServiceCredential (projectId, serviceId, environment)
    ApiKeyFilter->>Service: Authenticated ServicePrincipal
    Service->>Service: Rate limit (req/min, events/min, concurrency)
    Service->>Service: Validate -> Normalize -> Sanitize -> SHA-256 Fingerprint
    Service->>DB: Parameterized INSERT ... ON CONFLICT (service_id, event_id) DO NOTHING RETURNING event_id
    Service-->>Client: 201 INGESTED / 200 DUPLICATE / 409 CONFLICT (single) or 200 BatchSummary
```

## 3. Server-Derived Ownership

Ingestion endpoints never trust `projectId`, `serviceId`, or `environment` passed by clients. Those fields are derived strictly from the authenticated `ServicePrincipal` resolved from `X-IncidentIQ-API-Key`. Reserved ownership keys (`id`, `eventId`, `projectId`, `serviceId`, `environment`, `ingestedAt`) are also stripped from free-form `attributes`.
