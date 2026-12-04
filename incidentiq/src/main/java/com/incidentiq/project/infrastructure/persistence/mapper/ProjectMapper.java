package com.incidentiq.project.infrastructure.persistence.mapper;

import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectEntity;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberEntity;
import com.incidentiq.project.infrastructure.persistence.entity.ProjectMemberId;
import org.springframework.stereotype.Component;

@Component
public class ProjectMapper {

    public Project toDomain(ProjectEntity entity) {
        return Project.reconstitute(
                ProjectId.of(entity.getId()),
                entity.getName(),
                entity.getSlug(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getArchivedAt(),
                entity.getVersion()
        );
    }

    public ProjectEntity toNewEntity(Project project) {
        return new ProjectEntity(
                project.getId().value(),
                project.getName(),
                project.getSlug(),
                project.getDescription(),
                project.getStatus(),
                project.getCreatedBy(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                project.getArchivedAt()
        );
    }

    public ProjectMember toDomain(ProjectMemberEntity entity) {
        return ProjectMember.reconstitute(
                ProjectId.of(entity.getId().getProjectId()),
                entity.getId().getUserId(),
                entity.getRole(),
                entity.getAssignedBy(),
                entity.getJoinedAt(),
                entity.getUpdatedAt()
        );
    }

    public ProjectMemberEntity toEntity(ProjectMember member) {
        return new ProjectMemberEntity(
                new ProjectMemberId(member.getProjectId().value(), member.getUserId()),
                member.getRole(),
                member.getAssignedBy(),
                member.getJoinedAt(),
                member.getUpdatedAt()
        );
    }
}
