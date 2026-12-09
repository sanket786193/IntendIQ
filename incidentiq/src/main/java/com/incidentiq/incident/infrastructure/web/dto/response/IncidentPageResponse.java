package com.incidentiq.incident.infrastructure.web.dto.response;

import com.incidentiq.incident.application.result.IncidentPageResult;
import java.util.List;

public record IncidentPageResponse(
        List<IncidentResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        String nextCursor,
        boolean first,
        boolean last,
        boolean hasMore
) {
    public static IncidentPageResponse from(IncidentPageResult r) {
        return new IncidentPageResponse(
                r.content().stream().map(IncidentResponse::from).toList(),
                r.page(), r.size(), r.totalElements(), r.totalPages(),
                r.nextCursor(), r.first(), r.last(), r.hasMore()
        );
    }
}
