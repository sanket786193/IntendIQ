package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DetectionCandidateRepositoryPort {

    Optional<DetectionCandidate> findActiveByEpisodeId(UUID episodeId);

    Optional<DetectionCandidate> findByIdAndProjectId(UUID candidateId, UUID projectId);

    DetectionCandidate insertActive(DetectionCandidate candidate);

    void updateActiveObservation(
            UUID candidateId,
            IncidentSeverity severity,
            String reason,
            double observedValue,
            Instant windowStart,
            Instant windowEnd,
            Instant lastObservedAt
    );

    void markRecovered(UUID candidateId, Instant recoveredAt, String recoveryReason);

    List<DetectionCandidate> findPageByProject(
            UUID projectId,
            UUID serviceId,
            String environment,
            IncidentSeverity severity,
            UUID ruleId,
            EpisodeState state,
            String fingerprint,
            Instant startTime,
            Instant endTime,
            int page,
            int size
    );

    long countByProject(
            UUID projectId,
            UUID serviceId,
            String environment,
            IncidentSeverity severity,
            UUID ruleId,
            EpisodeState state,
            String fingerprint,
            Instant startTime,
            Instant endTime
    );

    long countAllActiveEpisodes();
}
