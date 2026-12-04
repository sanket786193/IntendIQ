package com.incidentiq.messaging.infrastructure.scheduler;

import com.incidentiq.messaging.application.usecase.OutboxPublishCoordinator;
import com.incidentiq.messaging.infrastructure.config.MessagingProperties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Spring-managed outbox polling scheduler with overlap guard, bounded concurrency pool,
 * and graceful shutdown lifecycle (stops claiming new work and awaits in-flight publishes).
 */
@Component
@ConditionalOnProperty(prefix = "incidentiq.messaging", name = {"enabled", "outbox.enabled"}, havingValue = "true")
public class OutboxPublisherLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisherLifecycle.class);

    private final OutboxPublishCoordinator coordinator;
    private final MessagingProperties properties;
    private final ThreadPoolExecutor executor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean pollActive = new AtomicBoolean(false);

    public OutboxPublisherLifecycle(OutboxPublishCoordinator coordinator, MessagingProperties properties) {
        this.coordinator = coordinator;
        this.properties = properties;
        int concurrency = Math.max(1, properties.getOutbox().getMaxConcurrentSends());
        int queueCapacity = Math.max(concurrency * 2, properties.getOutbox().getBatchSize());
        this.executor = new ThreadPoolExecutor(
                concurrency,
                concurrency,
                30L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                Thread.ofVirtual().name("outbox-pub-", 0).factory(),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    @Scheduled(fixedDelayString = "${incidentiq.messaging.outbox.poll-interval:1s}")
    public void pollAndPublish() {
        if (!running.get() || !pollActive.compareAndSet(false, true)) {
            return;
        }
        try {
            int recovered = coordinator.recoverExpiredClaims();
            if (recovered > 0) {
                log.warn("Recovered {} expired outbox processing claims", recovered);
            }
            while (running.get()) {
                int claimedCount = coordinator.publishNextBatch(executor);
                if (claimedCount < properties.getOutbox().getBatchSize()) {
                    break;
                }
            }
        } catch (Exception ex) {
            log.warn("Outbox polling cycle encountered error: {}", ex.getMessage());
        } finally {
            pollActive.set(false);
        }
    }

    @Override
    public void start() {
        running.set(true);
    }

    @Override
    public void stop() {
        running.set(false);
        executor.shutdown();
        try {
            long waitMs = Math.max(2000L, properties.getProducer().getSendTimeout().toMillis() + 2000L);
            if (!executor.awaitTermination(waitMs, TimeUnit.MILLISECONDS)) {
                log.warn("Outbox publisher graceful shutdown deadline elapsed; forcing remaining tasks to stop");
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public int getPhase() {
        // Stop before Kafka producer closes
        return Integer.MAX_VALUE - 100;
    }
}
