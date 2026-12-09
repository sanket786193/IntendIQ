package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface IncidentTimelineRepositoryPort {

    void append(IncidentTimelineEntry entry);

    List<IncidentTimelineEntry> findByIncidentId(UUID incidentId, Instant afterOccurredAt, UUID afterId, int limit);

    long countByIncidentId(UUID incidentId);

    List<IncidentTimelineEntry> findByIncidentIdPaged(UUID incidentId, int page, int size);
}
