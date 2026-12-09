package com.incidentiq.detection.application.port.in;

import com.incidentiq.detection.application.result.DetectionCandidateResult;
import java.util.Optional;
import java.util.UUID;

/**
 * Public read-only query port exposed by {@code detection} for downstream modules
 * such as {@code incident} to verify and inspect detection candidates/episodes
 * without accessing detection persistence internals.
 */
public interface DetectionQueryPort {

    Optional<DetectionCandidateResult> findCandidateById(UUID projectId, UUID candidateId);

    Optional<DetectionCandidateResult> findActiveCandidateByEpisodeId(UUID projectId, UUID episodeId);

    Optional<DetectionRuleSummary> findRuleSummary(UUID projectId, UUID ruleId);

    record DetectionRuleSummary(
            UUID ruleId,
            UUID projectId,
            String name,
            String description,
            String ruleType,
            String status,
            int windowSeconds,
            int cooldownSeconds,
            String severity,
            int revision
    ) {
    }
}
