package com.incidentiq.project.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.authorization.ProjectAuthorizationService;
import com.incidentiq.project.application.command.AddProjectMemberCommand;
import com.incidentiq.project.application.command.RemoveProjectMemberCommand;
import com.incidentiq.project.application.command.TransferProjectOwnershipCommand;
import com.incidentiq.project.application.command.UpdateProjectMemberRoleCommand;
import com.incidentiq.project.application.port.in.AddProjectMemberUseCase;
import com.incidentiq.project.application.port.in.ListProjectMembersUseCase;
import com.incidentiq.project.application.port.in.RemoveProjectMemberUseCase;
import com.incidentiq.project.application.port.in.TransferProjectOwnershipUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectMemberRoleUseCase;
import com.incidentiq.project.application.port.out.ProjectEventPublisherPort;
import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.application.result.ProjectMemberResult;
import com.incidentiq.project.domain.event.ProjectMemberAdded;
import com.incidentiq.project.domain.event.ProjectMemberRemoved;
import com.incidentiq.project.domain.event.ProjectMemberRoleChanged;
import com.incidentiq.project.domain.event.ProjectOwnershipTransferred;
import com.incidentiq.project.domain.exception.DuplicateProjectMemberException;
import com.incidentiq.project.domain.exception.InvalidProjectInputException;
import com.incidentiq.project.domain.exception.LastProjectOwnerException;
import com.incidentiq.project.domain.exception.ProjectMemberNotFoundException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages project team memberships, roles, and ownership transfers.
 * Mutating operations acquire a {@code PESSIMISTIC_WRITE} lock on the parent {@code projects}
 * row before checking/modifying the last-owner invariant to eliminate race conditions.
 */
@Service
public class ProjectMembershipService implements
        AddProjectMemberUseCase,
        ListProjectMembersUseCase,
        UpdateProjectMemberRoleUseCase,
        RemoveProjectMemberUseCase,
        TransferProjectOwnershipUseCase {

    private final ProjectRepositoryPort projectRepository;
    private final ProjectMemberRepositoryPort memberRepository;
    private final ProjectAuthorizationService authorizationService;
    private final UserLookupPort userLookupPort;
    private final RecordResourceAuditUseCase auditUseCase;
    private final ProjectEventPublisherPort eventPublisher;
    private final Clock clock;

    public ProjectMembershipService(
            ProjectRepositoryPort projectRepository,
            ProjectMemberRepositoryPort memberRepository,
            ProjectAuthorizationService authorizationService,
            UserLookupPort userLookupPort,
            RecordResourceAuditUseCase auditUseCase,
            ProjectEventPublisherPort eventPublisher,
            Clock clock
    ) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.authorizationService = authorizationService;
        this.userLookupPort = userLookupPort;
        this.auditUseCase = auditUseCase;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectMemberResult> listMembers(UUID projectId, UUID actingUserId) {
        authorizationService.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_PROJECT);
        List<ProjectMember> members = memberRepository.findAllByProjectId(ProjectId.of(projectId));
        Map<UUID, UserIdentityView> users = userLookupPort.findIdentitiesByIds(
                members.stream().map(ProjectMember::getUserId).toList()
        );
        return members.stream()
                .map(member -> toMemberResult(member, users.get(member.getUserId())))
                .toList();
    }

    @Override
    @Transactional
    public ProjectMemberResult addMember(AddProjectMemberCommand command) {
        authorizationService.requireAccess(command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_MEMBERS);
        Project project = lockActiveProject(command.projectId());

        Email targetEmail = Email.of(command.email());
        UserIdentityView targetUser = userLookupPort.findIdentityByEmail(targetEmail)
                .filter(user -> user.status() == UserStatus.ACTIVE)
                .orElseThrow(() -> new ProjectMemberNotFoundException("Active user with specified email was not found"));

        if (memberRepository.findByProjectIdAndUserId(project.getId(), targetUser.id()).isPresent()) {
            throw new DuplicateProjectMemberException("User is already a member of this project");
        }

        Instant now = Instant.now(clock);
        ProjectMember saved = memberRepository.saveNew(ProjectMember.create(
                project.getId(),
                targetUser.id(),
                command.role(),
                command.actingUserId(),
                now
        ));

        auditUseCase.record(
                command.actingUserId(),
                project.getId().value(),
                null,
                ResourceAuditAction.PROJECT_MEMBER_ADDED,
                "PROJECT_MEMBER",
                targetUser.id(),
                AuditOutcome.SUCCESS,
                Map.of("role", command.role().name())
        );

        eventPublisher.publish(new ProjectMemberAdded(
                UUID.randomUUID(), project.getId().value(), targetUser.id(),
                command.role(), command.actingUserId(), now
        ));

        return toMemberResult(saved, targetUser);
    }

    @Override
    @Transactional
    public ProjectMemberResult updateRole(UpdateProjectMemberRoleCommand command) {
        authorizationService.requireAccess(command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_MEMBERS);
        Project project = lockActiveProject(command.projectId());

        ProjectMember member = memberRepository.findByProjectIdAndUserId(project.getId(), command.targetUserId())
                .orElseThrow(() -> new ProjectMemberNotFoundException("Project member not found"));

        ProjectRole previousRole = member.getRole();
        if (previousRole == ProjectRole.OWNER && command.role() != ProjectRole.OWNER) {
            long ownerCount = memberRepository.countOwnersByProjectId(project.getId());
            if (ownerCount <= 1) {
                throw new LastProjectOwnerException("Cannot demote the final owner of the project");
            }
        }

        Instant now = Instant.now(clock);
        member.changeRole(command.role(), command.actingUserId(), now);
        ProjectMember updated = memberRepository.update(member);

        UserIdentityView userView = userLookupPort.findIdentityById(UserId.of(command.targetUserId())).orElse(null);

        auditUseCase.record(
                command.actingUserId(),
                project.getId().value(),
                null,
                ResourceAuditAction.PROJECT_MEMBER_ROLE_CHANGED,
                "PROJECT_MEMBER",
                command.targetUserId(),
                AuditOutcome.SUCCESS,
                Map.of("previousRole", previousRole.name(), "newRole", command.role().name())
        );

        eventPublisher.publish(new ProjectMemberRoleChanged(
                UUID.randomUUID(), project.getId().value(), command.targetUserId(),
                previousRole, command.role(), command.actingUserId(), now
        ));

        return toMemberResult(updated, userView);
    }

    @Override
    @Transactional
    public void removeMember(RemoveProjectMemberCommand command) {
        authorizationService.requireAccess(command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_MEMBERS);
        Project project = lockActiveProject(command.projectId());

        ProjectMember member = memberRepository.findByProjectIdAndUserId(project.getId(), command.targetUserId())
                .orElseThrow(() -> new ProjectMemberNotFoundException("Project member not found"));

        if (member.getRole() == ProjectRole.OWNER) {
            long ownerCount = memberRepository.countOwnersByProjectId(project.getId());
            if (ownerCount <= 1) {
                throw new LastProjectOwnerException("Cannot remove the final owner from the project");
            }
        }

        memberRepository.deleteByProjectIdAndUserId(project.getId(), command.targetUserId());
        Instant now = Instant.now(clock);

        auditUseCase.record(
                command.actingUserId(),
                project.getId().value(),
                null,
                ResourceAuditAction.PROJECT_MEMBER_REMOVED,
                "PROJECT_MEMBER",
                command.targetUserId(),
                AuditOutcome.SUCCESS,
                Map.of("removedRole", member.getRole().name())
        );

        eventPublisher.publish(new ProjectMemberRemoved(
                UUID.randomUUID(), project.getId().value(), command.targetUserId(), command.actingUserId(), now
        ));
    }

    @Override
    @Transactional
    public void transferOwnership(TransferProjectOwnershipCommand command) {
        authorizationService.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.TRANSFER_OWNERSHIP
        );
        Project project = lockActiveProject(command.projectId());

        if (command.newOwnerUserId().equals(command.actingUserId())) {
            throw new InvalidProjectInputException("New owner must be a different existing project member");
        }

        ProjectMember currentOwner = memberRepository.findByProjectIdAndUserId(project.getId(), command.actingUserId())
                .orElseThrow(() -> new ProjectMemberNotFoundException("Acting owner membership not found"));
        ProjectMember targetMember = memberRepository.findByProjectIdAndUserId(project.getId(), command.newOwnerUserId())
                .orElseThrow(() -> new ProjectMemberNotFoundException("Target new owner must already be a project member"));

        UserIdentityView targetUser = userLookupPort.findIdentityById(UserId.of(command.newOwnerUserId()))
                .filter(user -> user.status() == UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidProjectInputException("Target new owner must be an active user"));

        Instant now = Instant.now(clock);
        ProjectRole previousTargetRole = targetMember.getRole();
        targetMember.changeRole(ProjectRole.OWNER, command.actingUserId(), now);
        currentOwner.changeRole(ProjectRole.MAINTAINER, command.actingUserId(), now);

        memberRepository.update(targetMember);
        memberRepository.update(currentOwner);

        auditUseCase.record(
                command.actingUserId(),
                project.getId().value(),
                null,
                ResourceAuditAction.PROJECT_OWNERSHIP_TRANSFERRED,
                "PROJECT",
                project.getId().value(),
                AuditOutcome.SUCCESS,
                Map.of(
                        "previousOwnerId", command.actingUserId().toString(),
                        "newOwnerId", targetUser.id().toString(),
                        "previousNewOwnerRole", previousTargetRole.name()
                )
        );

        eventPublisher.publish(new ProjectOwnershipTransferred(
                UUID.randomUUID(), project.getId().value(), command.actingUserId(), targetUser.id(), now
        ));
    }

    private Project lockActiveProject(UUID projectId) {
        Project project = projectRepository.findByIdForUpdate(ProjectId.of(projectId))
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));
        project.ensureActive();
        return project;
    }

    private ProjectMemberResult toMemberResult(ProjectMember member, UserIdentityView user) {
        return new ProjectMemberResult(
                member.getUserId(),
                user != null ? user.firstName() : null,
                user != null ? user.lastName() : null,
                user != null ? user.email() : null,
                member.getRole(),
                member.getJoinedAt(),
                member.getUpdatedAt()
        );
    }
}
