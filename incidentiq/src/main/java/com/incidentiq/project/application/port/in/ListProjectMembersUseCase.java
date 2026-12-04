package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.result.ProjectMemberResult;
import java.util.List;
import java.util.UUID;

public interface ListProjectMembersUseCase {

    List<ProjectMemberResult> listMembers(UUID projectId, UUID actingUserId);
}
