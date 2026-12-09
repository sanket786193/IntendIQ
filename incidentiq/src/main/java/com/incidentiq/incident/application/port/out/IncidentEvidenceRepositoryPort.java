package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.model.IncidentEvidence;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface IncidentEvidenceRepositoryPort {

    boolean saveIfAbsent(IncidentEvidence evidence);

    int countByIncidentId(UUID incidentId);

    Map<UUID, Integer> countByIncidentIds(Collection<UUID> incidentIds);

    List<IncidentEvidence> findByIncidentId(UUID incidentId, int page, int size);

    int transferEvidenceToTarget(UUID sourceIncidentId, UUID targetIncidentId);
}
