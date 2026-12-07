package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public cross-module authorization and project-status port exposed by {@code project}.
 * Used by downstream modules ({@code service}, {@code detection}, {@code incident}, {@code notification}, {@code dashboard})
 * so operations enforce project RBAC and archival checks without accessing internal project repositories.
 */
public interface ProjectAccessPort {

    ProjectAccessContext requireAccess(UUID projectId, UUID actingUserId, ProjectPermission permission);

    Optional<ProjectStatus> findProjectStatus(UUID projectId);

    Optional<ProjectRole> findMemberRole(UUID projectId, UUID userId);

    default List<ProjectMemberSummary> listProjectMemberSummaries(UUID projectId) {
        return List.of();
    }

    default Optional<String> findProjectName(UUID projectId) {
        return Optional.empty();
    }

    record ProjectMemberSummary(UUID userId, ProjectRole role) {
    }
}
