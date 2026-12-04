package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.UpdateProjectCommand;
import com.incidentiq.project.application.result.ProjectResult;

public interface UpdateProjectUseCase {

    ProjectResult update(UpdateProjectCommand command);
}
