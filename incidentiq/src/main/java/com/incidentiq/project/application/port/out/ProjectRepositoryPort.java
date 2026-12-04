package com.incidentiq.project.application.port.out;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.query.ListProjectsQuery;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.model.Project;
import com.incidentiq.project.domain.model.ProjectId;
import java.util.Optional;

public interface ProjectRepositoryPort {

    boolean existsBySlug(String slug);

    Project saveNew(Project project);

    Project update(Project project);

    Optional<Project> findById(ProjectId projectId);

    Optional<Project> findByIdForUpdate(ProjectId projectId);

    PagedResponse<ProjectResult> findAccessibleProjects(ListProjectsQuery query);
}
