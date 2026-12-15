# service

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Register a monitored producer and issue a credential. A public identifier locates the verifier. Active service and project checks determine the trusted ingestion scope.

ServiceCredentialService.rotate locks the scoped service and the old credential and calls revoke before committing the successor. The immediate cutover avoids indefinite overlap but complicates rollout. Token hashing scales with input bytes. Test two simultaneous rotations and an inactive project.

## Walk the boundary



[ServiceCredentialService](../../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java)

```java
public ServiceCredentialService(
@Transactional
public GeneratedServiceCredentialResult generate(GenerateServiceCredentialCommand command) {
ProjectAccessContext access = projectAccessPort.requireAccess(
MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
throw new CredentialLimitExceededException(
auditUseCase.record(
eventPublisher.publish(new ServiceCredentialCreated(
return new GeneratedServiceCredentialResult(
@Transactional(readOnly = true)
public List<ServiceCredentialSummaryResult> listCredentials(UUID projectId, UUID serviceId, UUID actingUserId) {
projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_SERVICES);
MonitoredService service = serviceRepository.findByIdAndProjectId(ServiceId.of(serviceId), projectId)
.map(ServiceCredentialSummaryResult::from)
@Transactional
public GeneratedServiceCredentialResult rotate(RotateServiceCredentialCommand command) {
ProjectAccessContext access = projectAccessPort.requireAccess(
MonitoredService service = serviceRepository.findByIdAndProjectIdForUpdate(
.findByIdAndServiceIdForUpdate(command.credentialId(), service.getId())
throw new CredentialAlreadyRevokedException("Revoked credentials cannot be rotated");
auditUseCase.record(
eventPublisher.publish(new ServiceCredentialRotated(
```



[ServiceCredentialVerificationService](../../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialVerificationService.java)

```java
public ServiceCredentialVerificationService(
@Transactional(readOnly = true)
public VerifiedServiceCredential verify(String rawApiKey) {
ServiceCredential credential = credentialRepository.findByKeyIdentifier(parsed.keyIdentifier())
throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
MonitoredService service = serviceRepository.findById(credential.getServiceId())
throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
throw new InvalidServiceCredentialException(INVALID_CREDENTIAL_MSG);
return new VerifiedServiceCredential(
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, audit, project, reliability. Key tables touched or relied on — monitored_services, service_credentials. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[ServiceController](../../../src/main/java/com/incidentiq/service/infrastructure/web/controller/ServiceController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/services")
@PostMapping
@GetMapping
@GetMapping("/{serviceId}")
@PatchMapping("/{serviceId}")
@PostMapping("/{serviceId}/disable")
@PostMapping("/{serviceId}/enable")
@PostMapping("/{serviceId}/archive")
```

[ServiceCredentialController](../../../src/main/java/com/incidentiq/service/infrastructure/web/controller/ServiceCredentialController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/services/{serviceId}/credentials")
@PostMapping
@GetMapping
@PostMapping("/{credentialId}/rotate")
@PostMapping("/{credentialId}/revoke")
```

## Design review

Register a monitored producer and issue a credential. What breaks if you collapse the boundary between ServiceCredentialService and ServiceCredentialVerificationService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A key is rotated during traffic. Measure the overlap policy and test expiry with a fixed clock. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [ServiceLifecycleAndCredentialTest](../../../src/test/java/com/incidentiq/service/ServiceLifecycleAndCredentialTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [GenerateServiceCredentialCommand](../../../src/main/java/com/incidentiq/service/application/command/GenerateServiceCredentialCommand.java) · application.command.GenerateServiceCredentialCommand — record GenerateServiceCredentialCommand
- [RegisterServiceCommand](../../../src/main/java/com/incidentiq/service/application/command/RegisterServiceCommand.java) · application.command.RegisterServiceCommand — record RegisterServiceCommand
- [RevokeServiceCredentialCommand](../../../src/main/java/com/incidentiq/service/application/command/RevokeServiceCredentialCommand.java) · application.command.RevokeServiceCredentialCommand — record RevokeServiceCredentialCommand
- [RotateServiceCredentialCommand](../../../src/main/java/com/incidentiq/service/application/command/RotateServiceCredentialCommand.java) · application.command.RotateServiceCredentialCommand — record RotateServiceCredentialCommand
- [UpdateServiceCommand](../../../src/main/java/com/incidentiq/service/application/command/UpdateServiceCommand.java) · application.command.UpdateServiceCommand — record UpdateServiceCommand
- [ArchiveServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/ArchiveServiceUseCase.java) · application.port.in.ArchiveServiceUseCase — interface ArchiveServiceUseCase
- [DisableServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/DisableServiceUseCase.java) · application.port.in.DisableServiceUseCase — interface DisableServiceUseCase
- [EnableServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/EnableServiceUseCase.java) · application.port.in.EnableServiceUseCase — interface EnableServiceUseCase
- [GenerateServiceCredentialUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/GenerateServiceCredentialUseCase.java) · application.port.in.GenerateServiceCredentialUseCase — interface GenerateServiceCredentialUseCase
- [GetServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/GetServiceUseCase.java) · application.port.in.GetServiceUseCase — interface GetServiceUseCase
- [ListServiceCredentialsUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/ListServiceCredentialsUseCase.java) · application.port.in.ListServiceCredentialsUseCase — interface ListServiceCredentialsUseCase
- [ListServicesUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/ListServicesUseCase.java) · application.port.in.ListServicesUseCase — interface ListServicesUseCase
- [RegisterServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/RegisterServiceUseCase.java) · application.port.in.RegisterServiceUseCase — interface RegisterServiceUseCase
- [RevokeServiceCredentialUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/RevokeServiceCredentialUseCase.java) · application.port.in.RevokeServiceCredentialUseCase — interface RevokeServiceCredentialUseCase
- [RotateServiceCredentialUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/RotateServiceCredentialUseCase.java) · application.port.in.RotateServiceCredentialUseCase — interface RotateServiceCredentialUseCase
- [ServiceDirectoryPort](../../../src/main/java/com/incidentiq/service/application/port/in/ServiceDirectoryPort.java) · application.port.in.ServiceDirectoryPort — interface ServiceDirectoryPort
- [UpdateServiceUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/UpdateServiceUseCase.java) · application.port.in.UpdateServiceUseCase — interface UpdateServiceUseCase
- [VerifyServiceCredentialUseCase](../../../src/main/java/com/incidentiq/service/application/port/in/VerifyServiceCredentialUseCase.java) · application.port.in.VerifyServiceCredentialUseCase — interface VerifyServiceCredentialUseCase
- [ServiceCredentialCryptoPort](../../../src/main/java/com/incidentiq/service/application/port/out/ServiceCredentialCryptoPort.java) · application.port.out.ServiceCredentialCryptoPort — toString
- [ServiceCredentialPolicyPort](../../../src/main/java/com/incidentiq/service/application/port/out/ServiceCredentialPolicyPort.java) · application.port.out.ServiceCredentialPolicyPort — interface ServiceCredentialPolicyPort
- [ServiceCredentialRepositoryPort](../../../src/main/java/com/incidentiq/service/application/port/out/ServiceCredentialRepositoryPort.java) · application.port.out.ServiceCredentialRepositoryPort — interface ServiceCredentialRepositoryPort
- [ServiceEventPublisherPort](../../../src/main/java/com/incidentiq/service/application/port/out/ServiceEventPublisherPort.java) · application.port.out.ServiceEventPublisherPort — interface ServiceEventPublisherPort
- [ServiceRepositoryPort](../../../src/main/java/com/incidentiq/service/application/port/out/ServiceRepositoryPort.java) · application.port.out.ServiceRepositoryPort — interface ServiceRepositoryPort
- [ListServicesQuery](../../../src/main/java/com/incidentiq/service/application/query/ListServicesQuery.java) · application.query.ListServicesQuery — record ListServicesQuery
- [GeneratedServiceCredentialResult](../../../src/main/java/com/incidentiq/service/application/result/GeneratedServiceCredentialResult.java) · application.result.GeneratedServiceCredentialResult — toString
- [ServiceCredentialSummaryResult](../../../src/main/java/com/incidentiq/service/application/result/ServiceCredentialSummaryResult.java) · application.result.ServiceCredentialSummaryResult — from
- [ServiceResult](../../../src/main/java/com/incidentiq/service/application/result/ServiceResult.java) · application.result.ServiceResult — from
- [VerifiedServiceCredential](../../../src/main/java/com/incidentiq/service/application/result/VerifiedServiceCredential.java) · application.result.VerifiedServiceCredential — record VerifiedServiceCredential
- [ServiceCredentialService](../../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialService.java) · application.usecase.ServiceCredentialService — generate, listCredentials, rotate, revoke
- [ServiceCredentialVerificationService](../../../src/main/java/com/incidentiq/service/application/usecase/ServiceCredentialVerificationService.java) · application.usecase.ServiceCredentialVerificationService — verify
- [ServiceLifecycleService](../../../src/main/java/com/incidentiq/service/application/usecase/ServiceLifecycleService.java) · application.usecase.ServiceLifecycleService — setCachePort, register, getService, listServices, update, disable, enable, archive, existsInProject, findServiceNamesByProjectId
- [ServiceArchived](../../../src/main/java/com/incidentiq/service/domain/event/ServiceArchived.java) · domain.event.ServiceArchived — record ServiceArchived
- [ServiceCredentialCreated](../../../src/main/java/com/incidentiq/service/domain/event/ServiceCredentialCreated.java) · domain.event.ServiceCredentialCreated — record ServiceCredentialCreated
- [ServiceCredentialRevoked](../../../src/main/java/com/incidentiq/service/domain/event/ServiceCredentialRevoked.java) · domain.event.ServiceCredentialRevoked — record ServiceCredentialRevoked
- [ServiceCredentialRotated](../../../src/main/java/com/incidentiq/service/domain/event/ServiceCredentialRotated.java) · domain.event.ServiceCredentialRotated — record ServiceCredentialRotated
- [ServiceDisabled](../../../src/main/java/com/incidentiq/service/domain/event/ServiceDisabled.java) · domain.event.ServiceDisabled — record ServiceDisabled
- [ServiceEnabled](../../../src/main/java/com/incidentiq/service/domain/event/ServiceEnabled.java) · domain.event.ServiceEnabled — record ServiceEnabled
- [ServiceRegistered](../../../src/main/java/com/incidentiq/service/domain/event/ServiceRegistered.java) · domain.event.ServiceRegistered — record ServiceRegistered
- [ServiceUpdated](../../../src/main/java/com/incidentiq/service/domain/event/ServiceUpdated.java) · domain.event.ServiceUpdated — record ServiceUpdated
- [CredentialAlreadyRevokedException](../../../src/main/java/com/incidentiq/service/domain/exception/CredentialAlreadyRevokedException.java) · domain.exception.CredentialAlreadyRevokedException — class CredentialAlreadyRevokedException
- [CredentialLimitExceededException](../../../src/main/java/com/incidentiq/service/domain/exception/CredentialLimitExceededException.java) · domain.exception.CredentialLimitExceededException — class CredentialLimitExceededException
- [CredentialNotFoundException](../../../src/main/java/com/incidentiq/service/domain/exception/CredentialNotFoundException.java) · domain.exception.CredentialNotFoundException — class CredentialNotFoundException
- [DuplicateServiceException](../../../src/main/java/com/incidentiq/service/domain/exception/DuplicateServiceException.java) · domain.exception.DuplicateServiceException — class DuplicateServiceException
- [InvalidServiceCredentialException](../../../src/main/java/com/incidentiq/service/domain/exception/InvalidServiceCredentialException.java) · domain.exception.InvalidServiceCredentialException — class InvalidServiceCredentialException
- [InvalidServiceEnvironmentException](../../../src/main/java/com/incidentiq/service/domain/exception/InvalidServiceEnvironmentException.java) · domain.exception.InvalidServiceEnvironmentException — class InvalidServiceEnvironmentException
- [InvalidServiceInputException](../../../src/main/java/com/incidentiq/service/domain/exception/InvalidServiceInputException.java) · domain.exception.InvalidServiceInputException — class InvalidServiceInputException
- [InvalidServiceStatusException](../../../src/main/java/com/incidentiq/service/domain/exception/InvalidServiceStatusException.java) · domain.exception.InvalidServiceStatusException — class InvalidServiceStatusException
- [ServiceNotFoundException](../../../src/main/java/com/incidentiq/service/domain/exception/ServiceNotFoundException.java) · domain.exception.ServiceNotFoundException — class ServiceNotFoundException
- [CredentialStatus](../../../src/main/java/com/incidentiq/service/domain/model/CredentialStatus.java) · domain.model.CredentialStatus — enum CredentialStatus
- [MonitoredService](../../../src/main/java/com/incidentiq/service/domain/model/MonitoredService.java) · domain.model.MonitoredService — register, reconstitute, updateConfiguration, disable, enable, archive, ensureActive, generateSlug, getId, getProjectId
- [ServiceCredential](../../../src/main/java/com/incidentiq/service/domain/model/ServiceCredential.java) · domain.model.ServiceCredential — issueNew, reconstitute, isExpired, isRevoked, isUsable, revoke, getId, getServiceId, getKeyIdentifier, getSecretHash
- [ServiceEnvironment](../../../src/main/java/com/incidentiq/service/domain/model/ServiceEnvironment.java) · domain.model.ServiceEnvironment — shortCode
- [ServiceId](../../../src/main/java/com/incidentiq/service/domain/model/ServiceId.java) · domain.model.ServiceId — generate, of, toString
- [ServiceStatus](../../../src/main/java/com/incidentiq/service/domain/model/ServiceStatus.java) · domain.model.ServiceStatus — enum ServiceStatus
- [SecureServiceCredentialCryptoAdapter](../../../src/main/java/com/incidentiq/service/infrastructure/credential/SecureServiceCredentialCryptoAdapter.java) · infrastructure.credential.SecureServiceCredentialCryptoAdapter — generate, parseApiKey, matchesSecret, hashSecret
- [SecurityPropertiesCredentialPolicyAdapter](../../../src/main/java/com/incidentiq/service/infrastructure/credential/SecurityPropertiesCredentialPolicyAdapter.java) · infrastructure.credential.SecurityPropertiesCredentialPolicyAdapter — maxActivePerService, defaultExpirationDays, maxExpirationDays
- [ServiceCredentialProperties](../../../src/main/java/com/incidentiq/service/infrastructure/credential/ServiceCredentialProperties.java) · infrastructure.credential.ServiceCredentialProperties — getMaxActivePerService, setMaxActivePerService, getDefaultExpirationDays, setDefaultExpirationDays, getMaxExpirationDays, setMaxExpirationDays, getHmacSecret, setHmacSecret
- [SpringServiceEventPublisherAdapter](../../../src/main/java/com/incidentiq/service/infrastructure/event/SpringServiceEventPublisherAdapter.java) · infrastructure.event.SpringServiceEventPublisherAdapter — publish
- [ServiceCredentialPersistenceAdapter](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/adapter/ServiceCredentialPersistenceAdapter.java) · infrastructure.persistence.adapter.ServiceCredentialPersistenceAdapter — saveNew, update, countByServiceIdAndStatus, findAllByServiceId, findByIdAndServiceIdForUpdate, findByKeyIdentifier, touchLastUsedIfOlderThan
- [ServicePersistenceAdapter](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/adapter/ServicePersistenceAdapter.java) · infrastructure.persistence.adapter.ServicePersistenceAdapter — existsByProjectAndSlugAndEnvironment, existsByIdAndProjectId, findNamesByProjectIdAndIdIn, saveNew, update, findById, findByIdAndProjectId, findByIdAndProjectIdForUpdate, findByProject
- [MonitoredServiceEntity](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/MonitoredServiceEntity.java) · infrastructure.persistence.entity.MonitoredServiceEntity — getId, getProjectId, getName, setName, getSlug, getDescription, setDescription, getEnvironment, getTechnologyStack, setTechnologyStack
- [ServiceCredentialEntity](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/entity/ServiceCredentialEntity.java) · infrastructure.persistence.entity.ServiceCredentialEntity — getId, getServiceId, getKeyIdentifier, getSecretHash, getDisplayPrefix, getName, getStatus, setStatus, getCreatedBy, getCreatedAt
- [ServiceMapper](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/mapper/ServiceMapper.java) · infrastructure.persistence.mapper.ServiceMapper — toDomain, toNewEntity
- [SpringDataMonitoredServiceRepository](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/repository/SpringDataMonitoredServiceRepository.java) · infrastructure.persistence.repository.SpringDataMonitoredServiceRepository — interface SpringDataMonitoredServiceRepository
- [SpringDataServiceCredentialRepository](../../../src/main/java/com/incidentiq/service/infrastructure/persistence/repository/SpringDataServiceCredentialRepository.java) · infrastructure.persistence.repository.SpringDataServiceCredentialRepository — interface SpringDataServiceCredentialRepository
- [ServiceController](../../../src/main/java/com/incidentiq/service/infrastructure/web/controller/ServiceController.java) · infrastructure.web.controller.ServiceController — registerService, listServices, getService, updateService, disableService, enableService, archiveService
- [ServiceCredentialController](../../../src/main/java/com/incidentiq/service/infrastructure/web/controller/ServiceCredentialController.java) · infrastructure.web.controller.ServiceCredentialController — generateCredential, listCredentials, rotateCredential, revokeCredential
- [CreateServiceCredentialRequest](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/request/CreateServiceCredentialRequest.java) · infrastructure.web.dto.request.CreateServiceCredentialRequest — record CreateServiceCredentialRequest
- [RegisterServiceRequest](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/request/RegisterServiceRequest.java) · infrastructure.web.dto.request.RegisterServiceRequest — record RegisterServiceRequest
- [RotateServiceCredentialRequest](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/request/RotateServiceCredentialRequest.java) · infrastructure.web.dto.request.RotateServiceCredentialRequest — record RotateServiceCredentialRequest
- [UpdateServiceRequest](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/request/UpdateServiceRequest.java) · infrastructure.web.dto.request.UpdateServiceRequest — record UpdateServiceRequest
- [GeneratedServiceCredentialResponse](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/response/GeneratedServiceCredentialResponse.java) · infrastructure.web.dto.response.GeneratedServiceCredentialResponse — from, toString
- [ServiceCredentialSummaryResponse](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/response/ServiceCredentialSummaryResponse.java) · infrastructure.web.dto.response.ServiceCredentialSummaryResponse — from
- [ServiceResponse](../../../src/main/java/com/incidentiq/service/infrastructure/web/dto/response/ServiceResponse.java) · infrastructure.web.dto.response.ServiceResponse — from
