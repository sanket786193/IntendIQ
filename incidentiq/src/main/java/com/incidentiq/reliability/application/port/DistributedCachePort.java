package com.incidentiq.reliability.application.port;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Port for distributed cache-aside operations and post-commit invalidation.
 * Business authorization must always run before calling this port.
 */
public interface DistributedCachePort {

    <T> Optional<T> get(String key, Class<T> type);

    <T> T getOrLoad(String key, Duration ttl, Class<T> type, Supplier<T> loader);

    void put(String key, Object value, Duration ttl);

    void evict(String key);

    void evictByPattern(String keyPattern);

    boolean isHealthy();
}
