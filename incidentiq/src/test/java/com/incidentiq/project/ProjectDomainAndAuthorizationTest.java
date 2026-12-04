package com.incidentiq.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.authorization.ProjectAuthorizationService;
import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.domain.exception.InvalidProjectInputException;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectDomainAndAuthorizationTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private ProjectRepositoryPort projectRepository;
    @Mock
    private ProjectMemberRepositoryPort memberRepository;
    @Mock
    private RecordResourceAuditUseCase auditUseCase;

    @Test
    void slugGenerationAndLifecycleTransitionsEnforceInvariants() {
        Project project = Project.create("E-Commerce Platform!", "Core services", UUID.randomUUID(), NOW);
        assertThat(project.getSlug()).isEqualTo("e-commerce-platform");
        assertThat(project.getStatus()).isEqualTo(ProjectStatus.ACTIVE);

        assertThatThrownBy(() -> project.restore(NOW.plusSeconds(10)))
                .isInstanceOf(InvalidProjectInputException.class);

        project.archive(NOW.plusSeconds(20));
        assertThat(project.getStatus()).isEqualTo(ProjectStatus.ARCHIVED);

        assertThatThrownBy(() -> project.updateDetails("New Name", null, NOW.plusSeconds(30)))
                .isInstanceOf(ProjectArchivedException.class);
        assertThatThrownBy(() -> project.archive(NOW.plusSeconds(30)))
                .isInstanceOf(ProjectArchivedException.class);

        project.restore(NOW.plusSeconds(40));
        assertThat(project.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
        assertThat(project.getArchivedAt()).isNull();
    }

    @Test
    void permissionMatrixMatchesSpecification() {
        assertThat(ProjectPermission.ARCHIVE_PROJECT.isAllowed(ProjectRole.OWNER)).isTrue();
        assertThat(ProjectPermission.ARCHIVE_PROJECT.isAllowed(ProjectRole.MAINTAINER)).isFalse();
        assertThat(ProjectPermission.REGISTER_SERVICE.isAllowed(ProjectRole.MAINTAINER)).isTrue();
        assertThat(ProjectPermission.REGISTER_SERVICE.isAllowed(ProjectRole.RESPONDER)).isFalse();
        assertThat(ProjectPermission.VIEW_SERVICES.isAllowed(ProjectRole.VIEWER)).isTrue();
        assertThat(ProjectPermission.MANAGE_CREDENTIALS.isAllowed(ProjectRole.RESPONDER)).isFalse();
    }

    @Test
    void authorizationServiceConcealsNonMembersWith404AndAuditsInsufficientRole403() {
        ProjectAuthorizationService authz = new ProjectAuthorizationService(
                projectRepository, memberRepository, auditUseCase
        );

        UUID projectId = UUID.randomUUID();
        UUID nonMember = UUID.randomUUID();
        UUID viewer = UUID.randomUUID();
        Project project = Project.reconstitute(
                ProjectId.of(projectId), "Payments", "payments", null,
                ProjectStatus.ACTIVE, viewer, NOW, NOW, null, 0L
        );

        when(projectRepository.findById(ProjectId.of(projectId))).thenReturn(Optional.of(project));
        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), nonMember))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> authz.requireAccess(projectId, nonMember, ProjectPermission.VIEW_PROJECT))
                .isInstanceOf(ProjectNotFoundException.class);

        when(memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), viewer))
                .thenReturn(Optional.of(ProjectMember.create(
                        ProjectId.of(projectId), viewer, ProjectRole.VIEWER, viewer, NOW
                )));

        assertThatThrownBy(() -> authz.requireAccess(projectId, viewer, ProjectPermission.UPDATE_PROJECT))
                .isInstanceOf(ProjectAccessDeniedException.class);

        verify(auditUseCase).record(
                eq(viewer), eq(projectId), eq(null),
                eq(ResourceAuditAction.PROJECT_ACCESS_DENIED),
                eq("PROJECT"), eq(projectId), eq(AuditOutcome.DENIED), any()
        );
    }
}
