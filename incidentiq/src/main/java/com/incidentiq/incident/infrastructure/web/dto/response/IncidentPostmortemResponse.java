package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase.PostmortemReportResult;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.infrastructure.web.dto.response.IncidentTimelineResponse.TimelineEntryItem;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record IncidentPostmortemResponse(
        UUID id,
        UUID incidentId,
        String incidentReference,
        Instant incidentStartedAt,
        Instant incidentEndedAt,
        UUID responseCycleId,
        String summary,
        String impactDescription,
        String rootCause,
        String contributingFactors,
        String detectionEffectiveness,
        String mitigationActions,
        String resolutionActions,
        String lessonsLearned,
        List<String> preventiveActions,
        List<TimelineEntryItem> timeline,
        UUID followUpOwner,
        LocalDate followUpDueDate,
        String status,
        UUID createdBy,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public static IncidentPostmortemResponse from(PostmortemReportResult report) {
        IncidentPostmortem p = report.postmortem();
        return new IncidentPostmortemResponse(
                p.id(), p.incidentId(), report.incidentReference(),
                report.incidentStartedAt(), report.incidentEndedAt(),
                p.responseCycleId(), p.summary(), p.impactDescription(),
                p.rootCause(), p.contributingFactors(), p.detectionEffectiveness(),
                p.mitigationActions(), p.resolutionActions(), p.lessonsLearned(), p.preventiveActions(),
                report.timeline().stream().map(TimelineEntryItem::from).toList(),
                p.followUpOwner(), p.followUpDueDate(), p.status().name(), p.createdBy(), p.updatedBy(),
                p.createdAt(), p.updatedAt(), p.version()
        );
    }
}
