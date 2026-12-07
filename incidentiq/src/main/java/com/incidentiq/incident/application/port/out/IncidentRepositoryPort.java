package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentDetectionLink;
import com.incidentiq.incident.domain.model.IncidentResolution;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentRepositoryPort {

    String nextIncidentReference(UUID projectId);

    Incident insertNew(Incident incident);

    Incident insertManualIgnoringIdempotencyConflict(Incident incident);

    Incident insertAutomaticIgnoringEpisodeConflict(Incident incident);

    Incident updateWithExpectedVersion(Incident incident, long expectedVersion);

    Optional<Incident> findByIdAndProjectId(UUID incidentId, UUID projectId);

    Optional<Incident> findByPrimaryEpisodeId(UUID episodeId);

    Optional<Incident> findByManualIdempotencyKey(UUID projectId, String idempotencyKey);

    List<Incident> findTwoLockedOrderedById(UUID projectId, UUID firstIncidentId, UUID secondIncidentId);

    SearchPageResult search(ListIncidentsQuery query, Instant afterTimestamp, UUID afterId);

    boolean linkDetectionEpisodeIfAbsent(IncidentDetectionLink link);

    List<IncidentDetectionLink> findDetectionLinksByIncidentId(UUID incidentId);

    int transferDetectionLinks(UUID sourceIncidentId, UUID targetIncidentId);

    void insertAssignmentHistory(IncidentAssignment assignment);

    List<IncidentAssignment> findAssignmentHistory(UUID incidentId);

    IncidentResponseCycle insertResponseCycle(IncidentResponseCycle cycle);

    Optional<IncidentResponseCycle> findCurrentResponseCycle(UUID incidentId);

    void updateResponseCycle(IncidentResponseCycle cycle);

    IncidentResolution insertResolution(IncidentResolution resolution);

    List<IncidentResolution> findResolutionsByIncidentId(UUID incidentId);

    IncidentStatisticsResult computeStatistics(UUID projectId, Instant periodStart, Instant periodEnd);

    long countAllActiveIncidents();

    record SearchPageResult(
            List<Incident> items,
            long totalElements,
            boolean hasMore
    ) {
    }
}
