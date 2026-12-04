package com.incidentiq.project.application.port.out;

import com.incidentiq.project.domain.model.ProjectId;
import com.incidentiq.project.domain.model.ProjectMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepositoryPort {

    Optional<ProjectMember> findByProjectIdAndUserId(ProjectId projectId, UUID userId);

    List<ProjectMember> findAllByProjectId(ProjectId projectId);

    long countOwnersByProjectId(ProjectId projectId);

    ProjectMember saveNew(ProjectMember member);

    ProjectMember update(ProjectMember member);

    void deleteByProjectIdAndUserId(ProjectId projectId, UUID userId);

    int deleteAllByProjectId(ProjectId projectId);
}