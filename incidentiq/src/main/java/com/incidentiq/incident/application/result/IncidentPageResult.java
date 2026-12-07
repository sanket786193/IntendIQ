package com.incidentiq.incident.application.result;

import com.incidentiq.incident.domain.model.IncidentStatus;
import java.util.List;

public record IncidentPageResult(
        List<IncidentResult> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        String nextCursor,
        boolean first,
        boolean last,
        boolean hasMore
) {
}
