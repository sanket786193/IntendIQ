package com.incidentiq.project.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain representation of a user's membership and role within a specific {@link Project}.
 */
public final class ProjectMember {

    private final ProjectId projectId;
    private final UUID userId;
    private ProjectRole role;
    private UUID assignedBy;
    private final Instant joinedAt;
    private Instant updatedAt;

    private ProjectMember(
            ProjectId projectId,
            UUID userId,
            ProjectRole role,
            UUID assignedBy,
            Instant joinedAt,
            Instant updatedAt
    ) {
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.assignedBy = assignedBy;
        this.joinedAt = Objects.requireNonNull(joinedAt, "joinedAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static ProjectMember create(
            ProjectId projectId,
            UUID userId,
            ProjectRole role,
            UUID assignedBy,
            Instant now
    ) {
        return new ProjectMember(projectId, userId, role, assignedBy, now, now);
    }

    public static ProjectMember reconstitute(
            ProjectId projectId,
            UUID userId,
            ProjectRole role,
            UUID assignedBy,
            Instant joinedAt,
            Instant updatedAt
    ) {
        return new ProjectMember(projectId, userId, role, assignedBy, joinedAt, updatedAt);
    }

    public void changeRole(ProjectRole newRole, UUID updatedBy, Instant now) {
        this.role = Objects.requireNonNull(newRole, "newRole must not be null");
        this.assignedBy = updatedBy;
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public ProjectId getProjectId() {
        return projectId;
    }

    public UUID getUserId() {
        return userId;
    }

    public ProjectRole getRole() {
        return role;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
