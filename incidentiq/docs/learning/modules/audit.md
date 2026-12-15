# audit

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Convert actions, identities and outcomes into durable audit records. Separate sign-in events from project activity so operators can reconstruct a denial.

RecordAuthAuditService delegates to AuthAuditLogPersistenceAdapter.save with REQUIRES_NEW. A denied login can leave evidence even if caller work rolls back. ResourceAuditService has separate transaction annotations. Sanitizing m metadata entries costs at least O(m) visits. Independent commits cost an extra connection and cannot prove the outer operation succeeded.

## Walk the boundary



[ResourceAuditService](../../../src/main/java/com/incidentiq/audit/application/usecase/ResourceAuditService.java)

```java
public ResourceAuditService(ResourceAuditRepositoryPort repository, Clock clock) {
@Transactional
public void record(
MDC.get("correlationId"),
repository.save(record);
@Transactional(readOnly = true)
public PagedResponse<ResourceAuditRecord> listProjectAuditLogs(UUID projectId, int page, int size) {
return repository.findByProjectId(projectId, safePage, safeSize);
```



[RecordAuthAuditService](../../../src/main/java/com/incidentiq/audit/application/usecase/RecordAuthAuditService.java)

```java
public RecordAuthAuditService(AuthAuditRepositoryPort auditRepository, Clock clock) {
public void record(
: MDC.get("correlationId");
auditRepository.save(record);
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common. Key tables touched or relied on — auth_audit_logs, project_audit_logs. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

No REST controller in this package. Follow callers and the selected security chain. Background work must preserve the original scope independently of a browser session.

## Design review

Convert actions, identities and outcomes into durable audit records. What breaks if you collapse the boundary between ResourceAuditService and RecordAuthAuditService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — An outer transaction fails after an audit call. Verify which records survive rollback and whitelist metadata. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [ResourceAuditServiceTest](../../../src/test/java/com/incidentiq/audit/ResourceAuditServiceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [QueryProjectAuditUseCase](../../../src/main/java/com/incidentiq/audit/application/port/in/QueryProjectAuditUseCase.java) · application.port.in.QueryProjectAuditUseCase — interface QueryProjectAuditUseCase
- [RecordAuthAuditUseCase](../../../src/main/java/com/incidentiq/audit/application/port/in/RecordAuthAuditUseCase.java) · application.port.in.RecordAuthAuditUseCase — record security
- [RecordResourceAuditUseCase](../../../src/main/java/com/incidentiq/audit/application/port/in/RecordResourceAuditUseCase.java) · application.port.in.RecordResourceAuditUseCase — interface RecordResourceAuditUseCase
- [AuthAuditRepositoryPort](../../../src/main/java/com/incidentiq/audit/application/port/out/AuthAuditRepositoryPort.java) · application.port.out.AuthAuditRepositoryPort — interface AuthAuditRepositoryPort
- [ResourceAuditRepositoryPort](../../../src/main/java/com/incidentiq/audit/application/port/out/ResourceAuditRepositoryPort.java) · application.port.out.ResourceAuditRepositoryPort — interface ResourceAuditRepositoryPort
- [RecordAuthAuditService](../../../src/main/java/com/incidentiq/audit/application/usecase/RecordAuthAuditService.java) · application.usecase.RecordAuthAuditService — record
- [ResourceAuditService](../../../src/main/java/com/incidentiq/audit/application/usecase/ResourceAuditService.java) · application.usecase.ResourceAuditService — record, listProjectAuditLogs
- [AuditOutcome](../../../src/main/java/com/incidentiq/audit/domain/model/AuditOutcome.java) · domain.model.AuditOutcome — enum AuditOutcome
- [AuthAuditEventType](../../../src/main/java/com/incidentiq/audit/domain/model/AuthAuditEventType.java) · domain.model.AuthAuditEventType — enum AuthAuditEventType
- [AuthAuditRecord](../../../src/main/java/com/incidentiq/audit/domain/model/AuthAuditRecord.java) · domain.model.AuthAuditRecord — record AuthAuditRecord
- [ResourceAuditAction](../../../src/main/java/com/incidentiq/audit/domain/model/ResourceAuditAction.java) · domain.model.ResourceAuditAction — enum ResourceAuditAction
- [ResourceAuditRecord](../../../src/main/java/com/incidentiq/audit/domain/model/ResourceAuditRecord.java) · domain.model.ResourceAuditRecord — record for
- [AuthAuditLogPersistenceAdapter](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/AuthAuditLogPersistenceAdapter.java) · infrastructure.persistence.AuthAuditLogPersistenceAdapter — save
- [ResourceAuditLogPersistenceAdapter](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/ResourceAuditLogPersistenceAdapter.java) · infrastructure.persistence.ResourceAuditLogPersistenceAdapter — save, saveInNewTransaction, findByProjectId
- [AuthAuditLogEntity](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/AuthAuditLogEntity.java) · infrastructure.persistence.entity.AuthAuditLogEntity — getId, getUserId, getEventType, getOutcome, getCorrelationId, getMetadata, getCreatedAt
- [ResourceAuditLogEntity](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/entity/ResourceAuditLogEntity.java) · infrastructure.persistence.entity.ResourceAuditLogEntity — getId, getActingUserId, getProjectId, getServiceId, getAction, getResourceType, getResourceId, getOutcome, getCorrelationId, getMetadata
- [AuthAuditLogMapper](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/mapper/AuthAuditLogMapper.java) · infrastructure.persistence.mapper.AuthAuditLogMapper — toEntity
- [ResourceAuditLogMapper](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/mapper/ResourceAuditLogMapper.java) · infrastructure.persistence.mapper.ResourceAuditLogMapper — toEntity, toDomain
- [SpringDataAuthAuditLogRepository](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/repository/SpringDataAuthAuditLogRepository.java) · infrastructure.persistence.repository.SpringDataAuthAuditLogRepository — interface SpringDataAuthAuditLogRepository
- [SpringDataResourceAuditLogRepository](../../../src/main/java/com/incidentiq/audit/infrastructure/persistence/repository/SpringDataResourceAuditLogRepository.java) · infrastructure.persistence.repository.SpringDataResourceAuditLogRepository — interface SpringDataResourceAuditLogRepository
