package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.result.ProjectResult;
import java.util.UUID;

public interface GetProjectUseCase {

    ProjectResult getProject(UUID projectId, UUID actingUserId);
}
