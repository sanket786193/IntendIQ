package com.incidentiq.reliability.infrastructure.shutdown;

import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Coordinates clean, bounded shutdown across Kafka listeners, background drain hooks, and Redis listeners.
 */
@Component
public class GracefulShutdownLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(GracefulShutdownLifecycle.class);

    private final ReliabilityProperties properties;
    private final ObjectProvider<KafkaListenerEndpointRegistry> kafkaRegistryProvider;
    private final ObjectProvider<RedisMessageListenerContainer> redisListenerProvider;
    private final List<Runnable> drainHooks = new CopyOnWriteArrayList<>();
    private final AtomicBoolean running = new AtomicBoolean(false);

    public GracefulShutdownLifecycle(
            ReliabilityProperties properties,
            ObjectProvider<KafkaListenerEndpointRegistry> kafkaRegistryProvider,
            ObjectProvider<RedisMessageListenerContainer> redisListenerProvider
    ) {
        this.properties = properties;
        this.kafkaRegistryProvider = kafkaRegistryProvider;
        this.redisListenerProvider = redisListenerProvider;
    }

    public void registerDrainHook(Runnable hook) {
        if (hook != null) {
            drainHooks.add(hook);
        }
    }

    @Override
    public void start() {
        running.set(true);
    }

    @Override
    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        long deadlineMs = System.currentTimeMillis() + Math.max(1000L, properties.getShutdown().getDrainTimeout().toMillis());
        log.info("Initiating IncidentIQ graceful shutdown (drainTimeoutMs={})", properties.getShutdown().getDrainTimeout().toMillis());

        KafkaListenerEndpointRegistry kafkaRegistry = kafkaRegistryProvider.getIfAvailable();
        if (kafkaRegistry != null) {
            try {
                kafkaRegistry.stop();
            } catch (Exception ex) {
                log.warn("Error stopping Kafka listener containers cleanly: {}", ex.getMessage());
            }
        }

        for (Runnable hook : drainHooks) {
            if (System.currentTimeMillis() >= deadlineMs) {
                log.warn("Graceful shutdown drain timeout reached; proceeding with remaining shutdown");
                break;
            }
            try {
                hook.run();
            } catch (Exception ex) {
                log.warn("Graceful shutdown hook failed: {}", ex.getMessage());
            }
        }

        RedisMessageListenerContainer redisContainer = redisListenerProvider.getIfAvailable();
        if (redisContainer != null && redisContainer.isRunning()) {
            try {
                redisContainer.stop();
            } catch (Exception ex) {
                log.warn("Error stopping Redis Pub/Sub listener cleanly: {}", ex.getMessage());
            }
        }
        log.info("IncidentIQ graceful shutdown sequence completed");
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public int getPhase() {
        // Run slightly before web server/executor teardown completes
        return Integer.MAX_VALUE - 100;
    }
}
