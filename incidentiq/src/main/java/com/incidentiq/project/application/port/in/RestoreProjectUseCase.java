package com.incidentiq.project.application.port.in;

import com.incidentiq.project.application.result.ProjectResult;
import java.util.UUID;

public interface RestoreProjectUseCase {

    ProjectResult restore(UUID projectId, UUID actingUserId);
}
