package com.incidentiq.analysis.application.port.in;

import com.incidentiq.analysis.application.command.UpdateProjectAiSettingsCommand;
import com.incidentiq.analysis.application.port.out.InvestigationRepositoryPort.ProjectUsageSummary;
import com.incidentiq.analysis.domain.model.ProjectAiSettings;
import java.time.Instant;
import java.util.UUID;

public interface ProjectAiManagementUseCase {

    ProjectAiSettings getSettings(UUID projectId, UUID actingUserId);

    ProjectAiSettings updateSettings(UpdateProjectAiSettingsCommand command);

    ProjectUsageSummary getUsage(UUID projectId, UUID actingUserId, Instant from, Instant to);
}
