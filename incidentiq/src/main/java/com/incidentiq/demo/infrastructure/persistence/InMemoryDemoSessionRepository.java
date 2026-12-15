package com.incidentiq.demo.infrastructure.persistence;

import com.incidentiq.demo.application.port.out.DemoSessionRepositoryPort;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryDemoSessionRepository implements DemoSessionRepositoryPort {

    private final Map<UUID, Entry> store = new ConcurrentHashMap<>();

    @Override
    public void save(UUID sessionId, String tokenHash, DemoSessionSnapshot snapshot, int maxSessions, Instant now) {
        purgeExpired(now);
        while (store.size() >= Math.max(1, maxSessions)) {
            Optional<UUID> oldest = store.entrySet().stream()
                    .min(Comparator.comparing(e -> e.getValue().snapshot().createdAt()))
                    .map(Map.Entry::getKey);
            if (oldest.isPresent()) {
                store.remove(oldest.get());
            } else {
                break;
            }
        }
        store.put(sessionId, new Entry(tokenHash, snapshot));
    }

    @Override
    public Optional<StoredDemoSession> findById(UUID sessionId) {
        Entry entry = store.get(sessionId);
        return entry == null ? Optional.empty() : Optional.of(new StoredDemoSession(entry.tokenHash(), entry.snapshot()));
    }

    @Override
    public void updateSnapshot(UUID sessionId, DemoSessionSnapshot snapshot) {
        store.computeIfPresent(sessionId, (id, old) -> new Entry(old.tokenHash(), snapshot));
    }

    @Override
    public void deleteById(UUID sessionId) {
        store.remove(sessionId);
    }

    @Override
    public int purgeExpired(Instant now) {
        int removed = 0;
        for (Map.Entry<UUID, Entry> e : store.entrySet()) {
            if (!e.getValue().snapshot().expiresAt().isAfter(now) && store.remove(e.getKey(), e.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    private record Entry(String tokenHash, DemoSessionSnapshot snapshot) {
    }
}
