package com.incidentiq.project.infrastructure.persistence.entity;

import com.incidentiq.project.domain.model.ProjectRole;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_members")
public class ProjectMemberEntity {

    @EmbeddedId
    private ProjectMemberId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private ProjectRole role;

    @Column(name = "assigned_by")
    private UUID assignedBy;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProjectMemberEntity() {
    }

    public ProjectMemberEntity(
            ProjectMemberId id,
            ProjectRole role,
            UUID assignedBy,
            Instant joinedAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.role = role;
        this.assignedBy = assignedBy;
        this.joinedAt = joinedAt;
        this.updatedAt = updatedAt;
    }

    public ProjectMemberId getId() {
        return id;
    }

    public ProjectRole getRole() {
        return role;
    }

    public void setRole(ProjectRole role) {
        this.role = role;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public void setAssignedBy(UUID assignedBy) {
        this.assignedBy = assignedBy;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
