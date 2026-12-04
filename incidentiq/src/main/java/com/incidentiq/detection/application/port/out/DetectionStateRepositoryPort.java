package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.DetectionState;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DetectionStateRepositoryPort {

    /**
     * Inserts an initial {@code IDLE} state if absent and acquires a PostgreSQL row lock
     * ({@code FOR UPDATE}) so concurrent consumers cannot create duplicate active episodes.
     */
    DetectionState lockOrCreate(
            UUID ruleId,
            int ruleRevision,
            UUID projectId,
            UUID serviceId,
            String environment,
            String groupingFingerprint,
            Instant now
    );

    void update(DetectionState state);

    long countActiveGroupsForRule(UUID ruleId, int ruleRevision);

    boolean existsGroup(
            UUID projectId,
            UUID serviceId,
            String environment,
            UUID ruleId,
            int ruleRevision,
            String groupingFingerprint
    );

    List<DetectionState> findActiveStates(int limit);

    long countAllActiveStates();
}
