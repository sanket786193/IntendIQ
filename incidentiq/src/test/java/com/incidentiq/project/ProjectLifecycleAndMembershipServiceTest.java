package com.incidentiq.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.QueryProjectAuditUseCase;
import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.project.application.authorization.ProjectAuthorizationService;
import com.incidentiq.project.application.command.AddProjectMemberCommand;
import com.incidentiq.project.application.command.CreateProjectCommand;
import com.incidentiq.project.application.command.RemoveProjectMemberCommand;
import com.incidentiq.project.application.command.TransferProjectOwnershipCommand;
import com.incidentiq.project.application.command.UpdateProjectMemberRoleCommand;
import com.incidentiq.project.application.port.out.ProjectEventPublisherPort;
import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.application.result.ProjectMemberResult;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.application.usecase.ProjectLifecycleService;
import com.incidentiq.project.application.usecase.ProjectMembershipService;
import com.incidentiq.project.domain.event.ProjectCreated;
import com.incidentiq.project.domain.event.ProjectOwnershipTransferred;
import com.incidentiq.project.domain.exception.DuplicateProjectException;
import com.incidentiq.project.domain.exception.DuplicateProjectMemberException;
import com.incidentiq.project.domain.exception.LastProjectOwnerException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectLifecycleAndMembershipServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private ProjectRepositoryPort projectRepository;
    @Mock
    private ProjectMemberRepositoryPort memberRepository;
    @Mock
    private UserLookupPort userLookupPort;
    @Mock
    private RecordResourceAuditUseCase auditUseCase;
    @Mock
    private QueryProjectAuditUseCase queryAuditUseCase;
    @Mock
    private ProjectEventPublisherPort eventPublisher;

    private ProjectLifecycleService lifecycleService;
    private ProjectMembershipService membershipService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        ProjectAuthorizationService authz = new ProjectAuthorizationService(
                projectRepository, memberRepository, auditUseCase
        );
        lifecycleService = new ProjectLifecycleService(
                projectRepository, memberRepository, authz, userLookupPort,
                auditUseCase, queryAuditUseCase, eventPublisher, clock
        );
        membershipService = new ProjectMembershipService(
                projectRepository, memberRepository, authz, userLookupPort,
                auditUseCase, eventPublisher, clock
        );
    }

    @Test
    void createProjectAssignsCreatorAsOwnerAndPublishesEvent() {
        UUID userId = UUID.randomUUID();
        when(userLookupPort.findIdentityById(UserId.of(userId))).thenReturn(Optional.of(
                new UserIdentityView(userId, "John", "Doe", "john@example.com", UserStatus.ACTIVE)
        ));
        when(projectRepository.existsBySlug("e-commerce-platform")).thenReturn(false);
        when(projectRepository.saveNew(any())).thenAnswer(inv -> inv.getArgument(0));
        when(memberRepository.saveNew(any())).thenAnswer(inv -> inv.getArgument(0));

        ProjectResult result = lifecycleService.create(new CreateProjectCommand(
                userId, "E-Commerce Platform", "Production monitoring"
        ));

        assertThat(result.slug()).isEqualTo("e-commerce-platform");
        assertThat(result.currentUserRole()).isEqualTo(ProjectRole.OWNER);

        ArgumentCaptor<ProjectMember> memberCaptor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(memberRepository).saveNew(memberCaptor.capture());
        assertThat(memberCaptor.getValue().getRole()).isEqualTo(ProjectRole.OWNER);
        verify(eventPublisher).publish(any(ProjectCreated.class));
    }

    @Test
    void createProjectRejectsDuplicateSlug() {
        UUID userId = UUID.randomUUID();
        when(userLookupPort.findIdentityById(UserId.of(userId))).thenReturn(Optional.of(
                new UserIdentityView(userId, "John", "Doe", "john@example.com", UserStatus.ACTIVE)
        ));
        when(projectRepository.existsBySlug("e-commerce-platform")).thenReturn(true);

        assertThatThrownBy(() -> lifecycleService.create(new CreateProjectCommand(
                userId, "E-Commerce Platform", null
        ))).isInstanceOf(DuplicateProjectException.class);
    }

    @Test
    void preventsDuplicateMemberFinalOwnerRemovalAndFinalOwnerDemotion() {
        UUID projectId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID devId = UUID.randomUUID();
        Project project = Project.reconstitute(
                ProjectId.of(projectId), "Core", "core", null,
                ProjectStatus.ACTIVE, ownerId, FIXED_NOW, FIXED_NOW, null, 0L
        );
        ProjectMember ownerMember = ProjectMember.create(
                ProjectId.of(projectId), ownerId, ProjectRole.OWNER, ownerId, FIXED_NOW
        );

        when(projectRepository.findById(ProjectId.of(projectId))).thenReturn(Optional.of(project));
        when(projectRepository.findByIdForUpdate(ProjectId.of(projectId))).thenReturn(Optional.of(project));
        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), ownerId))
                .thenReturn(Optional.of(ownerMember));

        // Duplicate member
        when(userLookupPort.findIdentityByEmail(Email.of("dev@example.com"))).thenReturn(Optional.of(
                new UserIdentityView(devId, "Dev", "One", "dev@example.com", UserStatus.ACTIVE)
        ));
        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), devId)).thenReturn(Optional.of(
                ProjectMember.create(ProjectId.of(projectId), devId, ProjectRole.MAINTAINER, ownerId, FIXED_NOW)
        ));

        assertThatThrownBy(() -> membershipService.addMember(new AddProjectMemberCommand(
                projectId, ownerId, "dev@example.com", ProjectRole.MAINTAINER
        ))).isInstanceOf(DuplicateProjectMemberException.class);

        // Final owner removal & demotion
        when(memberRepository.countOwnersByProjectId(ProjectId.of(projectId))).thenReturn(1L);

        assertThatThrownBy(() -> membershipService.removeMember(
                new RemoveProjectMemberCommand(projectId, ownerId, ownerId)
        )).isInstanceOf(LastProjectOwnerException.class);

        assertThatThrownBy(() -> membershipService.updateRole(
                new UpdateProjectMemberRoleCommand(projectId, ownerId, ownerId, ProjectRole.MAINTAINER)
        )).isInstanceOf(LastProjectOwnerException.class);
    }

    @Test
    void ownershipTransferAtomicallySwapsRoles() {
        UUID projectId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID newOwnerId = UUID.randomUUID();
        Project project = Project.reconstitute(
                ProjectId.of(projectId), "Core", "core", null,
                ProjectStatus.ACTIVE, ownerId, FIXED_NOW, FIXED_NOW, null, 0L
        );
        ProjectMember currentOwner = ProjectMember.create(
                ProjectId.of(projectId), ownerId, ProjectRole.OWNER, ownerId, FIXED_NOW
        );
        ProjectMember maintainer = ProjectMember.create(
                ProjectId.of(projectId), newOwnerId, ProjectRole.MAINTAINER, ownerId, FIXED_NOW
        );

        when(projectRepository.findById(ProjectId.of(projectId))).thenReturn(Optional.of(project));
        when(projectRepository.findByIdForUpdate(ProjectId.of(projectId))).thenReturn(Optional.of(project));
        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), ownerId))
                .thenReturn(Optional.of(currentOwner));
        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), newOwnerId))
                .thenReturn(Optional.of(maintainer));
        when(userLookupPort.findIdentityById(UserId.of(newOwnerId))).thenReturn(Optional.of(
                new UserIdentityView(newOwnerId, "New", "Owner", "new@example.com", UserStatus.ACTIVE)
        ));
        when(memberRepository.update(any())).thenAnswer(inv -> inv.getArgument(0));

        membershipService.transferOwnership(new TransferProjectOwnershipCommand(projectId, ownerId, newOwnerId));

        assertThat(maintainer.getRole()).isEqualTo(ProjectRole.OWNER);
        assertThat(currentOwner.getRole()).isEqualTo(ProjectRole.MAINTAINER);
        verify(eventPublisher).publish(any(ProjectOwnershipTransferred.class));
    }
}
