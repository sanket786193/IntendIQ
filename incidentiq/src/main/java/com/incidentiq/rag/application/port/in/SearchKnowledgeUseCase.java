package com.incidentiq.rag.application.port.in;

import com.incidentiq.rag.application.command.SearchKnowledgeCommand;
import com.incidentiq.rag.application.command.UpdateProjectRagSettingsCommand;
import com.incidentiq.rag.application.result.KnowledgeSearchResponse;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import java.util.UUID;

public interface SearchKnowledgeUseCase {

    KnowledgeSearchResponse search(SearchKnowledgeCommand command);

    ProjectRagSettings getSettings(UUID projectId, UUID actingUserId);

    ProjectRagSettings updateSettings(UpdateProjectRagSettingsCommand command);
}
