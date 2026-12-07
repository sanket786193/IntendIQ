package com.incidentiq.incident.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.incident.application.command.SavePostmortemCommand;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentComment;
import com.incidentiq.incident.domain.model.IncidentCommentType;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.IncidentRelationship;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import com.incidentiq.incident.domain.model.IncidentResolution;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface IncidentCollaborationUseCase {

    TimelineCursorPage listTimeline(UUID projectId, UUID incidentId, UUID actingUserId, String cursor, int page, int size);

    List<IncidentAssignment> listAssignments(UUID projectId, UUID incidentId, UUID actingUserId);

    List<IncidentRelationship> listRelationships(UUID projectId, UUID incidentId, UUID actingUserId);

    PagedResponse<IncidentComment> listComments(UUID projectId, UUID incidentId, UUID actingUserId, int page, int size);

    IncidentComment addComment(UUID projectId, UUID incidentId, UUID actingUserId, IncidentCommentType commentType, String content);

    IncidentComment editComment(UUID projectId, UUID incidentId, UUID commentId, UUID actingUserId, String content, Long expectedVersion);

    IncidentComment redactComment(UUID projectId, UUID incidentId, UUID commentId, UUID actingUserId);

    List<IncidentEvidence> listEvidence(UUID projectId, UUID incidentId, UUID actingUserId, int page, int size);

    IncidentEvidence attachEvidence(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            IncidentEvidenceType evidenceType,
            String sourceResourceId,
            String summary,
            Instant sourceTimestamp
    );

    List<IncidentResolution> listResolutions(UUID projectId, UUID incidentId, UUID actingUserId);

    PostmortemReportResult getPostmortem(UUID projectId, UUID incidentId, UUID actingUserId);

    PostmortemReportResult savePostmortem(SavePostmortemCommand command);

    IncidentRelationship linkIncidents(
            UUID projectId,
            UUID sourceIncidentId,
            UUID targetIncidentId,
            UUID actingUserId,
            IncidentRelationshipType relationshipType,
            String reason
    );

    IncidentResult mergeIncidents(
            UUID projectId,
            UUID sourceIncidentId,
            UUID targetIncidentId,
            UUID actingUserId,
            String reason,
            Long expectedVersion
    );

    record TimelineCursorPage(
            List<IncidentTimelineEntry> content,
            long totalElements,
            String nextCursor,
            boolean hasMore
    ) {
    }

    record PostmortemReportResult(
            IncidentPostmortem postmortem,
            String incidentReference,
            Instant incidentStartedAt,
            Instant incidentEndedAt,
            List<IncidentTimelineEntry> timeline
    ) {
        public static PostmortemReportResult from(
                IncidentPostmortem postmortem,
                Incident incident,
                List<IncidentTimelineEntry> timeline
        ) {
            Instant startedAt = incident.getFirstObservedAt() != null
                    ? incident.getFirstObservedAt()
                    : incident.getCreatedAt();
            return new PostmortemReportResult(
                    postmortem,
                    incident.getIncidentReference(),
                    startedAt,
                    incident.getResolvedAt(),
                    timeline != null ? timeline : List.of()
            );
        }
    }
}
