package com.incidentiq.project.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.query.ListProjectsQuery;
import com.incidentiq.project.application.result.ProjectResult;

public interface ListProjectsUseCase {

    PagedResponse<ProjectResult> listProjects(ListProjectsQuery query);
}
