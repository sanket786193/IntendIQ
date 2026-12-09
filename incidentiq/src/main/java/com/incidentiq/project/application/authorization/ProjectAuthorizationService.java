package com.incidentiq.project.application.authorization;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.port.out.ProjectMemberRepositoryPort;
import com.incidentiq.project.application.port.out.ProjectRepositoryPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Centralized project-scoped RBAC evaluator.
 *
 * <p>Concealment policy: non-members and missing projects both receive {@link ProjectNotFoundException}
 * (HTTP 404) to prevent project ID enumeration / IDOR discovery, whereas verified members lacking the
 * required {@link ProjectPermission} receive {@link ProjectAccessDeniedException} (HTTP 403) with
 * an independent-transaction audit record. Global {@code ADMIN} does not silently bypass membership.
 */
@Service
public class ProjectAuthorizationService implements ProjectAccessPort {

    private final ProjectRepositoryPort projectRepository;
    private final ProjectMemberRepositoryPort memberRepository;
    private final RecordResourceAuditUseCase auditUseCase;

    public ProjectAuthorizationService(
            ProjectRepositoryPort projectRepository,
            ProjectMemberRepositoryPort memberRepository,
            RecordResourceAuditUseCase auditUseCase
    ) {
        this.projectRepository = projectRepository;
        this.memberRepository = memberRepository;
        this.auditUseCase = auditUseCase;
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectAccessContext requireAccess(UUID projectId, UUID actingUserId, ProjectPermission permission) {
        ProjectId pid = ProjectId.of(projectId);
        Project project = projectRepository.findById(pid)
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));

        ProjectMember member = memberRepository.findByProjectIdAndUserId(pid, actingUserId)
                .orElseThrow(() -> new ProjectNotFoundException("Project not found"));

        if (!permission.isAllowed(member.getRole())) {
            auditUseCase.record(
                    actingUserId,
                    projectId,
                    null,
                    ResourceAuditAction.PROJECT_ACCESS_DENIED,
                    "PROJECT",
                    projectId,
                    AuditOutcome.DENIED,
                    Map.of("requiredPermission", permission.name(), "memberRole", member.getRole().name())
            );
            throw new ProjectAccessDeniedException(
                    "Project role " + member.getRole() + " does not allow " + permission.name()
            );
        }

        return new ProjectAccessContext(projectId, project.getStatus(), member.getRole());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProjectStatus> findProjectStatus(UUID projectId) {
        return projectRepository.findById(ProjectId.of(projectId)).map(Project::getStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<com.incidentiq.project.domain.model.ProjectRole> findMemberRole(UUID projectId, UUID userId) {
        if (projectId == null || userId == null) {
            return Optional.empty();
        }
        return memberRepository.findByProjectIdAndUserId(ProjectId.of(projectId), userId)
                .map(ProjectMember::getRole);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectMemberSummary> listProjectMemberSummaries(UUID projectId) {
        if (projectId == null) {
            return List.of();
        }
        return memberRepository.findAllByProjectId(ProjectId.of(projectId)).stream()
                .map(m -> new ProjectMemberSummary(m.getUserId(), m.getRole()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> findProjectName(UUID projectId) {
        if (projectId == null) {
            return Optional.empty();
        }
        return projectRepository.findById(ProjectId.of(projectId)).map(Project::getName);
    }
}
