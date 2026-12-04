package com.incidentiq.project.application.result;

import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.util.UUID;

/**
 * Verified project membership & lifecycle snapshot returned by {@code ProjectAccessPort}.
 */
public record ProjectAccessContext(
        UUID projectId,
        ProjectStatus projectStatus,
        ProjectRole memberRole
) {
}
