package com.incidentiq.reliability.application.support;

import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ensures cache invalidation runs only after the enclosing PostgreSQL transaction commits,
 * preventing uncommitted dirty reads or premature re-population from stale DB snapshots.
 */
public final class PostCommitCacheInvalidation {

    private PostCommitCacheInvalidation() {
    }

    public static void afterCommit(Runnable action) {
        if (action == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    public static void evictKeyAfterCommit(DistributedCachePort cachePort, String key) {
        if (cachePort == null || key == null || key.isBlank()) {
            return;
        }
        afterCommit(() -> cachePort.evict(key));
    }

    public static void evictProjectScopeAfterCommit(DistributedCachePort cachePort, java.util.UUID projectId) {
        if (cachePort == null || projectId == null) {
            return;
        }
        afterCommit(() -> cachePort.evictByPattern(CacheKeyBuilder.projectInvalidationPattern(projectId)));
    }
}
