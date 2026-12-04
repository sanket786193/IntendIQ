# Service Management Architecture (Phase 03)

## 1. Overview

The `service` module (`com.incidentiq.service`) registers monitored microservices per project and environment (`DEVELOPMENT`, `STAGING`, `PRODUCTION`), manages lifecycle status (`ACTIVE`, `DISABLED`, `ARCHIVED`), and issues/verifies ingestion API credentials.

### Service Registration Sequence

```mermaid
sequenceDiagram
    actor Maint as OWNER / MAINTAINER
    participant Ctrl as ServiceController
    participant UC as ServiceLifecycleService
    participant ProjPort as ProjectAccessPort (project)
    participant Repo as ServiceRepositoryPort
    participant Audit as RecordResourceAuditUseCase (audit)

    Maint->>Ctrl: POST /api/v1/projects/{projectId}/services
    Ctrl->>UC: register(RegisterServiceCommand)
    UC->>ProjPort: requireAccess(projectId, userId, REGISTER_SERVICE)
    UC->>UC: verify projectStatus == ACTIVE
    UC->>UC: MonitoredService.register(...) [slug + env check]
    UC->>Repo: saveNew(service)
    UC->>Audit: record(SERVICE_REGISTERED, SUCCESS)
    UC-->>Ctrl: 201 Created + Location header
```

---

## 2. Lifecycle & Future Ingestion Integration

- **Service Status vs Runtime Health**: `ServiceStatus` (`ACTIVE`, `DISABLED`, `ARCHIVED`) governs administrative enablement and credential acceptance, not runtime uptime/latency health checks.
- **Same Logical Service Across Environments**: `(project_id, slug, environment)` uniqueness permits `Order Service` to exist independently in `DEVELOPMENT`, `STAGING`, and `PRODUCTION`.
- **Phase 04 Ingestion Handoff**: Incoming log ingestion requests will call `VerifyServiceCredentialUseCase.verify(rawApiKey)` to resolve `VerifiedServiceCredential(credentialId, serviceId, projectId, environment)` and enforce active service/project status.
