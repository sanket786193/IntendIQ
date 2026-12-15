package com.incidentiq.demo.application.port.out;

import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface DemoSessionRepositoryPort {

    void save(UUID sessionId, String tokenHash, DemoSessionSnapshot snapshot, int maxSessions, Instant now);

    Optional<StoredDemoSession> findById(UUID sessionId);

    void updateSnapshot(UUID sessionId, DemoSessionSnapshot snapshot);

    void deleteById(UUID sessionId);

    int purgeExpired(Instant now);

    record StoredDemoSession(
            String tokenHash,
            DemoSessionSnapshot snapshot
    ) {
    }
}
