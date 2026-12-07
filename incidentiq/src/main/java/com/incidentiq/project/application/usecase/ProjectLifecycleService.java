package com.incidentiq.project.application.usecase;

import com.incidentiq.audit.application.port.in.QueryProjectAuditUseCase;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.authorization.ProjectAuthorizationService;
import com.incidentiq.project.application.command.CreateProjectCommand;
import com.incidentiq.project.application.command.UpdateProjectCommand;
import com.incidentiq.project.application.port.in.ArchiveProjectUseCase;
import com.incidentiq.project.application.port.in.CreateProjectUseCase;
import com.incidentiq.project.application.port.in.GetProjectUseCase;
import com.incidentiq.project.application.port.in.ListProjectAuditLogsUseCase;
import com.incidentiq.project.application.port.in.ListProjectsUseCase;
import com.incidentiq.project.application.port.in.RestoreProjectUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectUseCase;
import com.incidentiq.project.application.port.out.ProjectEventPublisherPort;
import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.application.query.ListProjectsQuery;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.event.ProjectArchived;
import com.incidentiq.project.domain.event.ProjectCreated;
import com.incidentiq.project.domain.event.ProjectRestored;
import com.incidentiq.project.domain.event.ProjectUpdated;
import com.incidentiq.project.domain.exception.DuplicateProjectException;
import com.incidentiq.project.domain.exception.InvalidProjectInputException;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.support.PostCommitCacheInvalidation;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectLifecycleService implements
        CreateProjectUseCase,
        GetProjectUseCase,
        ListProjectsUseCase,
        UpdateProjectUseCase,
        ArchiveProjectUseCase,
        RestoreProjectUseCase,
        ListProjectAuditLogsUseCase {

    private final ProjectRepositoryPort projectRepository;
    private final ProjectMemberRepositoryPort memberRepository;
    private final ProjectAuthorizationService authorizationService;
    private final UserLookupPort userLookupPort;
    private final RecordResourceAuditUseCase auditUseCase;
    private final QueryProjectAuditUseCase queryAuditUseCase;
    private final ProjectEventPublisherPort eventPublisher;
    private final Clock clock;
    private DistributedCachePort cachePort;

    public ProjectLifecycleService(
            ProjectRepositoryPort projectRepository,
            ProjectMemberRepositoryPort memberRepository,
            ProjectAuthorizationService authorizationService,
            UserLookupPort userLookupPort,
            RecordResourceAuditUseCase auditUseCase,
            QueryProjectAuditUseCase queryAuditUseCase,
            ProjectEventPublisherPort eventPublisher,
            Clock clock
    ) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.authorizationService = authorizationService;
        this.userLookupPort = userLookupPort;
        this.auditUseCase = auditUseCase;
        this.queryAuditUseCase = queryAuditUseCase;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setCachePort(DistributedCachePort cachePort) {
        this.cachePort = cachePort;
    }

    @Override
    @Transactional
    public ProjectResult create(CreateProjectCommand command) {
        UserIdentityView creator = userLookupPort.findIdentityById(UserId.of(command.actingUserId()))
                .orElseThrow(() -> new ProjectAccessDeniedException("Authenticated user not found"));
        if (creator.status() != UserStatus.ACTIVE) {
            throw new ProjectAccessDeniedException("Only active users can create projects");
        }

        Instant now = Instant.now(clock);
        Project project = Project.create(command.name(), command.description(), command.actingUserId(), now);

        if (projectRepository.existsBySlug(project.getSlug())) {
            throw new DuplicateProjectException("A project with slug '" + project.getSlug() + "' already exists");
        }

        Project savedProject = projectRepository.saveNew(project);
        ProjectMember owner = ProjectMember.create(
                savedProject.getId(),
                command.actingUserId(),
                ProjectRole.OWNER,
                command.actingUserId(),
                now
        );
        memberRepository.saveNew(owner);

        auditUseCase.record(
                command.actingUserId(),
                savedProject.getId().value(),
                null,
                ResourceAuditAction.PROJECT_CREATED,
                "PROJECT",
                savedProject.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("name", savedProject.getName(), "slug", savedProject.getSlug())
        );

        eventPublisher.publish(new ProjectCreated(
                UUID.randomUUID(),
                savedProject.getId().value(),
                savedProject.getSlug(),
                command.actingUserId(),
                now
        ));

        return ProjectResult.from(savedProject, ProjectRole.OWNER);
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectResult getProject(UUID projectId, UUID actingUserId) {
        ProjectAccessContext access = authorizationService.requireAccess(
                projectId, actingUserId, ProjectPermission.VIEW_PROJECT
        );
        if (cachePort != null) {
            CachedProjectMetadata cached = cachePort.getOrLoad(
                    CacheKeyBuilder.projectMetadata(projectId),
                    Duration.ofMinutes(10),
                    CachedProjectMetadata.class,
                    () -> {
                        Project project = projectRepository.findById(ProjectId.of(projectId))
                                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));
                        return new CachedProjectMetadata(
                                project.getId().value(),
                                project.getName(),
                                project.getSlug(),
                                project.getDescription(),
                                project.getStatus(),
                                project.getCreatedAt(),
                                project.getUpdatedAt(),
                                project.getArchivedAt());
                    });
            return new ProjectResult(
                    cached.id(), cached.name(), cached.slug(), cached.description(),
                    cached.status(), access.memberRole(), cached.createdAt(), cached.updatedAt(), cached.archivedAt());
        }
        Project project = projectRepository.findById(ProjectId.of(projectId))
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));
        return ProjectResult.from(project, access.memberRole());
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ProjectResult> listProjects(ListProjectsQuery query) {
        return projectRepository.findAccessibleProjects(query);
    }

    @Override
    @Transactional
    public ProjectResult update(UpdateProjectCommand command) {
        if (command.name() == null && command.description() == null) {
            throw new InvalidProjectInputException("At least one updatable field (name or description) must be provided");
        }

        ProjectAccessContext access = authorizationService.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.UPDATE_PROJECT
        );
        Project project = projectRepository.findByIdForUpdate(ProjectId.of(command.projectId()))
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));

        String previousName = project.getName();
        Instant now = Instant.now(clock);
        project.updateDetails(command.name(), command.description(), now);
        Project updated = projectRepository.update(project);

        auditUseCase.record(
                command.actingUserId(),
                updated.getId().value(),
                null,
                ResourceAuditAction.PROJECT_UPDATED,
                "PROJECT",
                updated.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("previousName", previousName, "newName", updated.getName())
        );

        eventPublisher.publish(new ProjectUpdated(
                UUID.randomUUID(), updated.getId().value(), command.actingUserId(), now
        ));
        PostCommitCacheInvalidation.evictKeyAfterCommit(cachePort, CacheKeyBuilder.projectMetadata(updated.getId().value()));

        return ProjectResult.from(updated, access.memberRole());
    }

    @Override
    @Transactional
    public ProjectResult archive(UUID projectId, UUID actingUserId) {
        ProjectAccessContext access = authorizationService.requireAccess(
                projectId, actingUserId, ProjectPermission.ARCHIVE_PROJECT
        );
        Project project = projectRepository.findByIdForUpdate(ProjectId.of(projectId))
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));

        Instant now = Instant.now(clock);
        project.archive(now);
        Project updated = projectRepository.update(project);

        auditUseCase.record(
                actingUserId,
                updated.getId().value(),
                null,
                ResourceAuditAction.PROJECT_ARCHIVED,
                "PROJECT",
                updated.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("status", updated.getStatus().name())
        );

        eventPublisher.publish(new ProjectArchived(
                UUID.randomUUID(), updated.getId().value(), actingUserId, now
        ));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, updated.getId().value());

        return ProjectResult.from(updated, access.memberRole());
    }

    @Override
    @Transactional
    public ProjectResult restore(UUID projectId, UUID actingUserId) {
        ProjectAccessContext access = authorizationService.requireAccess(
                projectId, actingUserId, ProjectPermission.RESTORE_PROJECT
        );
        Project project = projectRepository.findByIdForUpdate(ProjectId.of(projectId))
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));

        Instant now = Instant.now(clock);
        project.restore(now);
        Project updated = projectRepository.update(project);

        auditUseCase.record(
                actingUserId,
                updated.getId().value(),
                null,
                ResourceAuditAction.PROJECT_RESTORED,
                "PROJECT",
                updated.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of("status", updated.getStatus().name())
        );

        eventPublisher.publish(new ProjectRestored(
                UUID.randomUUID(), updated.getId().value(), actingUserId, now
        ));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, updated.getId().value());

        return ProjectResult.from(updated, access.memberRole());
    }

    private record CachedProjectMetadata(
            UUID id,
            String name,
            String slug,
            String description,
            ProjectStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant archivedAt
    ) {
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ResourceAuditRecord> listAuditLogs(UUID projectId, UUID actingUserId, int page, int size) {
        authorizationService.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_PROJECT);
        return queryAuditUseCase.listProjectAuditLogs(projectId, page, size);
    }
}
