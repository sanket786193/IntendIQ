package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.util.Optional;
import java.util.UUID;

/**
 * Public cross-module authorization and project-status port exposed by {@code project}.
 * Used by {@code service} so service operations enforce project RBAC and archival checks
 * without accessing internal project repositories.
 */
public interface ProjectAccessPort {

    ProjectAccessContext requireAccess(UUID projectId, UUID actingUserId, ProjectPermission permission);

    Optional<ProjectStatus> findProjectStatus(UUID projectId);
}
