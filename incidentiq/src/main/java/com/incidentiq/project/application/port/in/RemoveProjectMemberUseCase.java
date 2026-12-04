package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.command.RemoveProjectMemberCommand;

public interface RemoveProjectMemberUseCase {

    void removeMember(RemoveProjectMemberCommand command);
}
