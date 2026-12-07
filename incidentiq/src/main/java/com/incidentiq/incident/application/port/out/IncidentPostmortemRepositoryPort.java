package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.model.IncidentPostmortem;
import java.util.Optional;
import java.util.UUID;

public interface IncidentPostmortemRepositoryPort {

    Optional<IncidentPostmortem> findByIncidentId(UUID incidentId);

    IncidentPostmortem saveNew(IncidentPostmortem postmortem);

    IncidentPostmortem update(IncidentPostmortem postmortem, long expectedVersion);
}
