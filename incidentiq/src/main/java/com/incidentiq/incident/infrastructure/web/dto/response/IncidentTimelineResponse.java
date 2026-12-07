package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase.TimelineCursorPage;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record IncidentTimelineResponse(
        List<TimelineEntryItem> content,
        long totalElements,
        String nextCursor,
        boolean hasMore
) {
    public static IncidentTimelineResponse from(TimelineCursorPage page) {
        return new IncidentTimelineResponse(
                page.content().stream().map(TimelineEntryItem::from).toList(),
                page.totalElements(),
                page.nextCursor(),
                page.hasMore()
        );
    }

    public record TimelineEntryItem(
            UUID id,
            UUID incidentId,
            String eventType,
            String actorType,
            UUID actorId,
            String previousStatus,
            String newStatus,
            String summary,
            Map<String, Object> metadata,
            String correlationId,
            Instant occurredAt,
            Instant recordedAt
    ) {
        public static TimelineEntryItem from(IncidentTimelineEntry e) {
            return new TimelineEntryItem(
                    e.id(), e.incidentId(), e.eventType().name(), e.actorType().name(), e.actorId(),
                    e.previousStatus() != null ? e.previousStatus().name() : null,
                    e.newStatus() != null ? e.newStatus().name() : null,
                    e.summary(), e.metadata(), e.correlationId(), e.occurredAt(), e.recordedAt()
            );
        }
    }
}
