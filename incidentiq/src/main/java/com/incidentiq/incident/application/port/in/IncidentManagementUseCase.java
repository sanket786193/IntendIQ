package com.incidentiq.incident.application.port.in;

import com.incidentiq.incident.application.command.CreateManualIncidentCommand;
import com.incidentiq.incident.application.command.ResolveIncidentCommand;
import com.incidentiq.incident.application.command.UpdateIncidentDetailsCommand;
import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentPageResult;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import java.time.Instant;
import java.util.UUID;

public interface IncidentManagementUseCase {

    IncidentResult createManualIncident(CreateManualIncidentCommand command);

    IncidentResult getIncident(UUID projectId, UUID incidentId, UUID actingUserId);

    IncidentPageResult listIncidents(ListIncidentsQuery query);

    IncidentResult updateDetails(UpdateIncidentDetailsCommand command);

    IncidentResult acknowledge(UUID projectId, UUID incidentId, UUID actingUserId, Long expectedVersion);

    IncidentResult assign(UUID projectId, UUID incidentId, UUID actingUserId, UUID assigneeUserId, String reason, Long expectedVersion);

    IncidentResult unassign(UUID projectId, UUID incidentId, UUID actingUserId, String reason, Long expectedVersion);

    IncidentResult startInvestigation(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String investigationSummary,
            String suspectedCause,
            Long expectedVersion
    );

    IncidentResult changeSeverity(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            IncidentSeverity severity,
            String reason,
            Long expectedVersion
    );

    IncidentResult mitigate(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String summary,
            Long expectedVersion
    );

    IncidentResult resolve(ResolveIncidentCommand command);

    IncidentResult reopen(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String reason,
            Long expectedVersion
    );

    IncidentStatisticsResult getStatistics(UUID projectId, UUID actingUserId, Instant from, Instant to);
}
