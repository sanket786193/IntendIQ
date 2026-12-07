package com.incidentiq.reliability.application.port;

import java.time.Duration;
import java.util.Optional;

/**
 * Optional advisory distributed lock port for background coordination tasks.
 * Never used to guarantee correctness where PostgreSQL transactions or constraints apply.
 */
public interface DistributedLockPort {

    record DistributedLockToken(String key, String ownerToken) {
    }

    Optional<DistributedLockToken> tryAcquire(String lockKey, Duration ttl);

    void release(DistributedLockToken token);
}
