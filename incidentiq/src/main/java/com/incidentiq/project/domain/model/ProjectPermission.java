package com.incidentiq.project.domain.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Authoritative permission matrix for project-scoped operations.
 */
public enum ProjectPermission {
    VIEW_PROJECT(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER, ProjectRole.RESPONDER, ProjectRole.VIEWER)),
    UPDATE_PROJECT(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER)),
    ARCHIVE_PROJECT(EnumSet.of(ProjectRole.OWNER)),
    RESTORE_PROJECT(EnumSet.of(ProjectRole.OWNER)),
    MANAGE_MEMBERS(EnumSet.of(ProjectRole.OWNER)),
    TRANSFER_OWNERSHIP(EnumSet.of(ProjectRole.OWNER)),
    VIEW_SERVICES(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER, ProjectRole.RESPONDER, ProjectRole.VIEWER)),
    REGISTER_SERVICE(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER)),
    UPDATE_SERVICE(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER)),
    ARCHIVE_SERVICE(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER)),
    MANAGE_CREDENTIALS(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER)),
    VIEW_DETECTIONS(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER, ProjectRole.RESPONDER, ProjectRole.VIEWER)),
    MANAGE_DETECTION_RULES(EnumSet.of(ProjectRole.OWNER, ProjectRole.MAINTAINER));

    private final Set<ProjectRole> allowedRoles;

    ProjectPermission(Set<ProjectRole> allowedRoles) {
        this.allowedRoles = allowedRoles;
    }

    public boolean isAllowed(ProjectRole role) {
        return role != null && allowedRoles.contains(role);
    }
}
