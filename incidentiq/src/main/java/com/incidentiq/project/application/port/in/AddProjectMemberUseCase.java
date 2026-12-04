package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.AddProjectMemberCommand;
import com.incidentiq.project.application.result.ProjectMemberResult;

public interface AddProjectMemberUseCase {

    ProjectMemberResult addMember(AddProjectMemberCommand command);
}
