package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.model.IncidentComment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentCommentRepositoryPort {

    IncidentComment saveNew(IncidentComment comment);

    Optional<IncidentComment> findByIdAndIncidentId(UUID commentId, UUID incidentId);

    IncidentComment update(IncidentComment comment);

    List<IncidentComment> findByIncidentId(UUID incidentId, int page, int size);

    long countByIncidentId(UUID incidentId);
}
