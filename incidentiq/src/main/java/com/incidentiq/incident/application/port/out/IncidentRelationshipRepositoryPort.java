package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.model.IncidentRelationship;
import java.util.List;
import java.util.UUID;

public interface IncidentRelationshipRepositoryPort {

    boolean saveIfAbsent(IncidentRelationship relationship);

    List<IncidentRelationship> findByIncidentId(UUID incidentId);
}
