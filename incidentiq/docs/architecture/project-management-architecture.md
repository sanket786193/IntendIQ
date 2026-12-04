# Project Management Architecture (Phase 03)

## 1. Module Design

The `project` module (`com.incidentiq.project`) manages monitoring workspaces (`Project`), team memberships (`ProjectMember`), project-scoped RBAC (`ProjectAuthorizationService`), and atomic ownership transfers using Hexagonal Architecture.

### Project Creation Sequence

```mermaid
sequenceDiagram
    actor User as Authenticated User
    participant Ctrl as ProjectController
    participant UC as ProjectLifecycleService
    participant UserPort as UserLookupPort (user)
    participant ProjRepo as ProjectRepositoryPort
    participant MemRepo as ProjectMemberRepositoryPort
    participant Audit as RecordResourceAuditUseCase (audit)

    User->>Ctrl: POST /api/v1/projects
    Ctrl->>UC: create(CreateProjectCommand)
    UC->>UserPort: findIdentityById(actingUserId)
    UC->>UC: Project.create(...) [generate slug]
    UC->>ProjRepo: saveNew(project)
    UC->>MemRepo: saveNew(ProjectMember OWNER)
    UC->>Audit: record(PROJECT_CREATED, SUCCESS)
    UC-->>Ctrl: 201 Created + Location header
```

### Ownership Transfer Sequence (Concurrency-Protected)

```mermaid
sequenceDiagram
    actor Owner as Current OWNER
    participant Ctrl as ProjectMembershipController
    participant UC as ProjectMembershipService
    participant AuthZ as ProjectAuthorizationService
    participant ProjRepo as ProjectRepositoryPort

    Owner->>Ctrl: POST /api/v1/projects/{id}/transfer-ownership
    Ctrl->>UC: transferOwnership(cmd)
    UC->>AuthZ: requireAccess(projectId, actorId, TRANSFER_OWNERSHIP)
    UC->>ProjRepo: findByIdForUpdate(projectId) [SELECT ... FOR UPDATE]
    UC->>UC: verify project ACTIVE & target is ACTIVE member
    UC->>UC: promote target -> OWNER, demote actor -> MAINTAINER
    UC-->>Ctrl: 204 No Content
```
