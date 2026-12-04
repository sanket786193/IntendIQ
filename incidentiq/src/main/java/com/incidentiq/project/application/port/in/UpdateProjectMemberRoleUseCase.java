package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.UpdateProjectMemberRoleCommand;
import com.incidentiq.project.application.result.ProjectMemberResult;

public interface UpdateProjectMemberRoleUseCase {

    ProjectMemberResult updateRole(UpdateProjectMemberRoleCommand command);
}
