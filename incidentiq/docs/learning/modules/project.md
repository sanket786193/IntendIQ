# project

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

A user creates or reads a project. Membership and a requested permission determine access. Metadata caching saves reads after authorization.

ProjectMembershipService.listMembers checks VIEW_PROJECT. addMember and updateRole require MANAGE_MEMBERS. Lifecycle mutation uses findByIdForUpdate while metadata reads authorize first. Listing m members must represent O(m) items. A membership cache would need explicit revocation semantics.

## Walk the boundary



[ProjectLifecycleService](../../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java)

```java
public ProjectLifecycleService(
public void setCachePort(DistributedCachePort cachePort) {
@Transactional
public ProjectResult create(CreateProjectCommand command) {
throw new ProjectAccessDeniedException("Only active users can create projects");
throw new DuplicateProjectException("A project with slug '" + project.getSlug() + "' already exists");
auditUseCase.record(
eventPublisher.publish(new ProjectCreated(
@Transactional(readOnly = true)
public ProjectResult getProject(UUID projectId, UUID actingUserId) {
ProjectAccessContext access = authorizationService.requireAccess(
Project project = projectRepository.findById(ProjectId.of(projectId))
return new CachedProjectMetadata(
return new ProjectResult(
Project project = projectRepository.findById(ProjectId.of(projectId))
@Transactional(readOnly = true)
public PagedResponse<ProjectResult> listProjects(ListProjectsQuery query) {
@Transactional
public ProjectResult update(UpdateProjectCommand command) {
throw new InvalidProjectInputException("At least one updatable field (name or description) must be provided");
ProjectAccessContext access = authorizationService.requireAccess(
Project project = projectRepository.findByIdForUpdate(ProjectId.of(command.projectId()))
```



[ProjectAuthorizationService](../../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java)

```java
public ProjectAuthorizationService(
@Transactional(readOnly = true)
public ProjectAccessContext requireAccess(UUID projectId, UUID actingUserId, ProjectPermission permission) {
Project project = projectRepository.findById(pid)
ProjectMember member = memberRepository.findByProjectIdAndUserId(pid, actingUserId)
auditUseCase.record(
throw new ProjectAccessDeniedException(
return new ProjectAccessContext(projectId, project.getStatus(), member.getRole());
@Transactional(readOnly = true)
public Optional<ProjectStatus> findProjectStatus(UUID projectId) {
return projectRepository.findById(ProjectId.of(projectId)).map(Project::getStatus);
@Transactional(readOnly = true)
public Optional<com.incidentiq.project.domain.model.ProjectRole> findMemberRole(UUID projectId, UUID userId) {
return memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), userId)
.map(ProjectMember::getRole);
@Transactional(readOnly = true)
public List<ProjectMemberSummary> listProjectMemberSummaries(UUID projectId) {
.map(m -> new ProjectMemberSummary(m.getUserId(), m.getRole()))
@Transactional(readOnly = true)
public Optional<String> findProjectName(UUID projectId) {
return projectRepository.findById(ProjectId.of(projectId)).map(Project::getName);
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — audit, common, reliability, user. Key tables touched or relied on — projects, project_members. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[ProjectController](../../../src/main/java/com/incidentiq/project/infrastructure/web/controller/ProjectController.java)

```java
@RequestMapping("/api/v1/projects")
@PostMapping
@GetMapping
@GetMapping("/{projectId}")
@PatchMapping("/{projectId}")
@PostMapping("/{projectId}/archive")
@PostMapping("/{projectId}/restore")
@GetMapping("/{projectId}/audit-logs")
```

[ProjectMembershipController](../../../src/main/java/com/incidentiq/project/infrastructure/web/controller/ProjectMembershipController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}")
@GetMapping("/members")
@PostMapping("/members")
@PatchMapping("/members/{userId}")
@DeleteMapping("/members/{userId}")
@PostMapping("/transfer-ownership")
```

## Design review

A user creates or reads a project. What breaks if you collapse the boundary between ProjectLifecycleService and ProjectAuthorizationService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A removed member retries a warm-cache read. Add a revocation regression test before increasing TTL. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [ProjectAndServicePostgresIntegrationTest](../../../src/test/java/com/incidentiq/project/ProjectAndServicePostgresIntegrationTest.java), [ProjectAndServiceWebSecurityTest](../../../src/test/java/com/incidentiq/project/ProjectAndServiceWebSecurityTest.java), [ProjectDomainAndAuthorizationTest](../../../src/test/java/com/incidentiq/project/ProjectDomainAndAuthorizationTest.java), [ProjectLifecycleAndMembershipServiceTest](../../../src/test/java/com/incidentiq/project/ProjectLifecycleAndMembershipServiceTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [ProjectAuthorizationService](../../../src/main/java/com/incidentiq/project/application/authorization/ProjectAuthorizationService.java) · application.authorization.ProjectAuthorizationService — requireAccess, findProjectStatus, findMemberRole, listProjectMemberSummaries, findProjectName
- [AddProjectMemberCommand](../../../src/main/java/com/incidentiq/project/application/command/AddProjectMemberCommand.java) · application.command.AddProjectMemberCommand — record AddProjectMemberCommand
- [CreateProjectCommand](../../../src/main/java/com/incidentiq/project/application/command/CreateProjectCommand.java) · application.command.CreateProjectCommand — record CreateProjectCommand
- [RemoveProjectMemberCommand](../../../src/main/java/com/incidentiq/project/application/command/RemoveProjectMemberCommand.java) · application.command.RemoveProjectMemberCommand — record RemoveProjectMemberCommand
- [TransferProjectOwnershipCommand](../../../src/main/java/com/incidentiq/project/application/command/TransferProjectOwnershipCommand.java) · application.command.TransferProjectOwnershipCommand — record TransferProjectOwnershipCommand
- [UpdateProjectCommand](../../../src/main/java/com/incidentiq/project/application/command/UpdateProjectCommand.java) · application.command.UpdateProjectCommand — record UpdateProjectCommand
- [UpdateProjectMemberRoleCommand](../../../src/main/java/com/incidentiq/project/application/command/UpdateProjectMemberRoleCommand.java) · application.command.UpdateProjectMemberRoleCommand — record UpdateProjectMemberRoleCommand
- [AddProjectMemberUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/AddProjectMemberUseCase.java) · application.port.in.AddProjectMemberUseCase — interface AddProjectMemberUseCase
- [ArchiveProjectUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/ArchiveProjectUseCase.java) · application.port.in.ArchiveProjectUseCase — interface ArchiveProjectUseCase
- [CreateProjectUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/CreateProjectUseCase.java) · application.port.in.CreateProjectUseCase — interface CreateProjectUseCase
- [GetProjectUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/GetProjectUseCase.java) · application.port.in.GetProjectUseCase — interface GetProjectUseCase
- [ListProjectAuditLogsUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/ListProjectAuditLogsUseCase.java) · application.port.in.ListProjectAuditLogsUseCase — interface ListProjectAuditLogsUseCase
- [ListProjectMembersUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/ListProjectMembersUseCase.java) · application.port.in.ListProjectMembersUseCase — interface ListProjectMembersUseCase
- [ListProjectsUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/ListProjectsUseCase.java) · application.port.in.ListProjectsUseCase — interface ListProjectsUseCase
- [ProjectAccessPort](../../../src/main/java/com/incidentiq/project/application/port/in/ProjectAccessPort.java) · application.port.in.ProjectAccessPort — interface ProjectAccessPort
- [RemoveProjectMemberUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/RemoveProjectMemberUseCase.java) · application.port.in.RemoveProjectMemberUseCase — interface RemoveProjectMemberUseCase
- [RestoreProjectUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/RestoreProjectUseCase.java) · application.port.in.RestoreProjectUseCase — interface RestoreProjectUseCase
- [TransferProjectOwnershipUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/TransferProjectOwnershipUseCase.java) · application.port.in.TransferProjectOwnershipUseCase — interface TransferProjectOwnershipUseCase
- [UpdateProjectMemberRoleUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/UpdateProjectMemberRoleUseCase.java) · application.port.in.UpdateProjectMemberRoleUseCase — interface UpdateProjectMemberRoleUseCase
- [UpdateProjectUseCase](../../../src/main/java/com/incidentiq/project/application/port/in/UpdateProjectUseCase.java) · application.port.in.UpdateProjectUseCase — interface UpdateProjectUseCase
- [ProjectEventPublisherPort](../../../src/main/java/com/incidentiq/project/application/port/out/ProjectEventPublisherPort.java) · application.port.out.ProjectEventPublisherPort — interface ProjectEventPublisherPort
- [ProjectMemberRepositoryPort](../../../src/main/java/com/incidentiq/project/application/port/out/ProjectMemberRepositoryPort.java) · application.port.out.ProjectMemberRepositoryPort — interface ProjectMemberRepositoryPort
- [ProjectRepositoryPort](../../../src/main/java/com/incidentiq/project/application/port/out/ProjectRepositoryPort.java) · application.port.out.ProjectRepositoryPort — interface ProjectRepositoryPort
- [ListProjectsQuery](../../../src/main/java/com/incidentiq/project/application/query/ListProjectsQuery.java) · application.query.ListProjectsQuery — record ListProjectsQuery
- [ProjectAccessContext](../../../src/main/java/com/incidentiq/project/application/result/ProjectAccessContext.java) · application.result.ProjectAccessContext — record ProjectAccessContext
- [ProjectMemberResult](../../../src/main/java/com/incidentiq/project/application/result/ProjectMemberResult.java) · application.result.ProjectMemberResult — record ProjectMemberResult
- [ProjectResult](../../../src/main/java/com/incidentiq/project/application/result/ProjectResult.java) · application.result.ProjectResult — from
- [ProjectLifecycleService](../../../src/main/java/com/incidentiq/project/application/usecase/ProjectLifecycleService.java) · application.usecase.ProjectLifecycleService — setCachePort, create, getProject, listProjects, update, archive, restore, listAuditLogs
- [ProjectMembershipService](../../../src/main/java/com/incidentiq/project/application/usecase/ProjectMembershipService.java) · application.usecase.ProjectMembershipService — listMembers, addMember, updateRole, removeMember, transferOwnership
- [ProjectArchived](../../../src/main/java/com/incidentiq/project/domain/event/ProjectArchived.java) · domain.event.ProjectArchived — record ProjectArchived
- [ProjectCreated](../../../src/main/java/com/incidentiq/project/domain/event/ProjectCreated.java) · domain.event.ProjectCreated — record ProjectCreated
- [ProjectMemberAdded](../../../src/main/java/com/incidentiq/project/domain/event/ProjectMemberAdded.java) · domain.event.ProjectMemberAdded — record ProjectMemberAdded
- [ProjectMemberRemoved](../../../src/main/java/com/incidentiq/project/domain/event/ProjectMemberRemoved.java) · domain.event.ProjectMemberRemoved — record ProjectMemberRemoved
- [ProjectMemberRoleChanged](../../../src/main/java/com/incidentiq/project/domain/event/ProjectMemberRoleChanged.java) · domain.event.ProjectMemberRoleChanged — record ProjectMemberRoleChanged
- [ProjectOwnershipTransferred](../../../src/main/java/com/incidentiq/project/domain/event/ProjectOwnershipTransferred.java) · domain.event.ProjectOwnershipTransferred — record ProjectOwnershipTransferred
- [ProjectRestored](../../../src/main/java/com/incidentiq/project/domain/event/ProjectRestored.java) · domain.event.ProjectRestored — record ProjectRestored
- [ProjectUpdated](../../../src/main/java/com/incidentiq/project/domain/event/ProjectUpdated.java) · domain.event.ProjectUpdated — record ProjectUpdated
- [DuplicateProjectException](../../../src/main/java/com/incidentiq/project/domain/exception/DuplicateProjectException.java) · domain.exception.DuplicateProjectException — class DuplicateProjectException
- [DuplicateProjectMemberException](../../../src/main/java/com/incidentiq/project/domain/exception/DuplicateProjectMemberException.java) · domain.exception.DuplicateProjectMemberException — class DuplicateProjectMemberException
- [InvalidProjectInputException](../../../src/main/java/com/incidentiq/project/domain/exception/InvalidProjectInputException.java) · domain.exception.InvalidProjectInputException — class InvalidProjectInputException
- [InvalidProjectRoleException](../../../src/main/java/com/incidentiq/project/domain/exception/InvalidProjectRoleException.java) · domain.exception.InvalidProjectRoleException — class InvalidProjectRoleException
- [LastProjectOwnerException](../../../src/main/java/com/incidentiq/project/domain/exception/LastProjectOwnerException.java) · domain.exception.LastProjectOwnerException — class LastProjectOwnerException
- [ProjectAccessDeniedException](../../../src/main/java/com/incidentiq/project/domain/exception/ProjectAccessDeniedException.java) · domain.exception.ProjectAccessDeniedException — class ProjectAccessDeniedException
- [ProjectArchivedException](../../../src/main/java/com/incidentiq/project/domain/exception/ProjectArchivedException.java) · domain.exception.ProjectArchivedException — class ProjectArchivedException
- [ProjectMemberNotFoundException](../../../src/main/java/com/incidentiq/project/domain/exception/ProjectMemberNotFoundException.java) · domain.exception.ProjectMemberNotFoundException — class ProjectMemberNotFoundException
- [ProjectNotFoundException](../../../src/main/java/com/incidentiq/project/domain/exception/ProjectNotFoundException.java) · domain.exception.ProjectNotFoundException — class ProjectNotFoundException
- [Project](../../../src/main/java/com/incidentiq/project/domain/model/Project.java) · domain.model.Project — create, reconstitute, updateDetails, archive, restore, ensureActive, generateSlug, getId, getName, getSlug
- [ProjectId](../../../src/main/java/com/incidentiq/project/domain/model/ProjectId.java) · domain.model.ProjectId — generate, of, toString
- [ProjectMember](../../../src/main/java/com/incidentiq/project/domain/model/ProjectMember.java) · domain.model.ProjectMember — create, reconstitute, changeRole, getProjectId, getUserId, getRole, getAssignedBy, getJoinedAt, getUpdatedAt
- [ProjectPermission](../../../src/main/java/com/incidentiq/project/domain/model/ProjectPermission.java) · domain.model.ProjectPermission — isAllowed
- [ProjectRole](../../../src/main/java/com/incidentiq/project/domain/model/ProjectRole.java) · domain.model.ProjectRole — enum ProjectRole
- [ProjectStatus](../../../src/main/java/com/incidentiq/project/domain/model/ProjectStatus.java) · domain.model.ProjectStatus — enum ProjectStatus
- [SpringProjectEventPublisherAdapter](../../../src/main/java/com/incidentiq/project/infrastructure/event/SpringProjectEventPublisherAdapter.java) · infrastructure.event.SpringProjectEventPublisherAdapter — publish
- [ProjectMemberPersistenceAdapter](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/adapter/ProjectMemberPersistenceAdapter.java) · infrastructure.persistence.adapter.ProjectMemberPersistenceAdapter — findByProjectIdAndUserId, findAllByProjectId, countOwnersByProjectId, saveNew, update, deleteByProjectIdAndUserId, deleteAllByProjectId
- [ProjectPersistenceAdapter](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/adapter/ProjectPersistenceAdapter.java) · infrastructure.persistence.adapter.ProjectPersistenceAdapter — existsBySlug, saveNew, update, findById, findByIdForUpdate, findAccessibleProjects
- [ProjectEntity](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectEntity.java) · infrastructure.persistence.entity.ProjectEntity — getId, getName, setName, getSlug, getDescription, setDescription, getStatus, setStatus, getCreatedBy, getCreatedAt
- [ProjectMemberEntity](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectMemberEntity.java) · infrastructure.persistence.entity.ProjectMemberEntity — getId, getRole, setRole, getAssignedBy, setAssignedBy, getJoinedAt, getUpdatedAt, setUpdatedAt
- [ProjectMemberId](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/entity/ProjectMemberId.java) · infrastructure.persistence.entity.ProjectMemberId — getProjectId, getUserId, equals, hashCode
- [ProjectMapper](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/mapper/ProjectMapper.java) · infrastructure.persistence.mapper.ProjectMapper — toDomain, toNewEntity, toEntity
- [ProjectWithRoleProjection](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/repository/ProjectWithRoleProjection.java) · infrastructure.persistence.repository.ProjectWithRoleProjection — record ProjectWithRoleProjection
- [SpringDataProjectMemberRepository](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/repository/SpringDataProjectMemberRepository.java) · infrastructure.persistence.repository.SpringDataProjectMemberRepository — interface SpringDataProjectMemberRepository
- [SpringDataProjectRepository](../../../src/main/java/com/incidentiq/project/infrastructure/persistence/repository/SpringDataProjectRepository.java) · infrastructure.persistence.repository.SpringDataProjectRepository — interface SpringDataProjectRepository
- [ProjectController](../../../src/main/java/com/incidentiq/project/infrastructure/web/controller/ProjectController.java) · infrastructure.web.controller.ProjectController — createProject, listProjects, getProject, updateProject, archiveProject, restoreProject, listProjectAuditLogs
- [ProjectMembershipController](../../../src/main/java/com/incidentiq/project/infrastructure/web/controller/ProjectMembershipController.java) · infrastructure.web.controller.ProjectMembershipController — listMembers, addMember, updateMemberRole, removeMember, transferOwnership
- [AddProjectMemberRequest](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/request/AddProjectMemberRequest.java) · infrastructure.web.dto.request.AddProjectMemberRequest — record AddProjectMemberRequest
- [CreateProjectRequest](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/request/CreateProjectRequest.java) · infrastructure.web.dto.request.CreateProjectRequest — record CreateProjectRequest
- [TransferProjectOwnershipRequest](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/request/TransferProjectOwnershipRequest.java) · infrastructure.web.dto.request.TransferProjectOwnershipRequest — record TransferProjectOwnershipRequest
- [UpdateProjectMemberRoleRequest](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/request/UpdateProjectMemberRoleRequest.java) · infrastructure.web.dto.request.UpdateProjectMemberRoleRequest — record UpdateProjectMemberRoleRequest
- [UpdateProjectRequest](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/request/UpdateProjectRequest.java) · infrastructure.web.dto.request.UpdateProjectRequest — record UpdateProjectRequest
- [ProjectAuditLogResponse](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/response/ProjectAuditLogResponse.java) · infrastructure.web.dto.response.ProjectAuditLogResponse — from
- [ProjectMemberResponse](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/response/ProjectMemberResponse.java) · infrastructure.web.dto.response.ProjectMemberResponse — from
- [ProjectResponse](../../../src/main/java/com/incidentiq/project/infrastructure/web/dto/response/ProjectResponse.java) · infrastructure.web.dto.response.ProjectResponse — from
