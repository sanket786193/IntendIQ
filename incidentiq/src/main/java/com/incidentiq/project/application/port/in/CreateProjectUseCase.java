package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.CreateProjectCommand;
import com.incidentiq.project.application.result.ProjectResult;

public interface CreateProjectUseCase {

    ProjectResult create(CreateProjectCommand command);
}
