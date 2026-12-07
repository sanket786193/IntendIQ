package com.incidentiq.notification.infrastructure.sse;

import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.notification.application.port.in.RealtimeEventStreamUseCase;
import com.incidentiq.notification.application.port.out.RealtimeStreamPort;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.reliability.application.port.RealtimeCrossInstanceBusPort;
import com.incidentiq.reliability.application.port.RealtimeCrossInstanceBusPort.RealtimeFanOutMessage;
import com.incidentiq.reliability.infrastructure.shutdown.GracefulShutdownLifecycle;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.ObjectMapper;

/**
 * Authenticated, project-scoped SSE connection registry supporting multiple active subscribers
 * with connection bounds, heartbeats, membership revalidation, and automatic dead-client cleanup.
 */
@Component
public class SseNotificationBrokerAdapter implements RealtimeStreamPort, RealtimeEventStreamUseCase {

    private static final Logger log = LoggerFactory.getLogger(SseNotificationBrokerAdapter.class);

    private final SseProperties properties;
    private final ProjectAccessPort projectAccessPort;
    private final Map<UUID, Set<SubscriberRegistration>> projectSubscribers = new ConcurrentHashMap<>();
    private final String instanceId = UUID.randomUUID().toString();
    private volatile long lastMembershipSweepMs = 0L;
    private RealtimeCrossInstanceBusPort crossInstanceBus;
    private ObjectMapper objectMapper;

    public SseNotificationBrokerAdapter(SseProperties properties, ProjectAccessPort projectAccessPort) {
        this.properties = properties;
        this.projectAccessPort = projectAccessPort;
    }

    @Autowired(required = false)
    public void configureShutdownHook(GracefulShutdownLifecycle shutdownLifecycle) {
        if (shutdownLifecycle != null) {
            shutdownLifecycle.registerDrainHook(this::closeAllConnections);
        }
    }

    @Autowired(required = false)
    public void configureCrossInstanceBus(
            RealtimeCrossInstanceBusPort crossInstanceBus,
            ObjectMapper objectMapper
    ) {
        this.crossInstanceBus = crossInstanceBus;
        this.objectMapper = objectMapper;
        if (this.crossInstanceBus != null && this.objectMapper != null) {
            this.crossInstanceBus.subscribe(msg -> {
                if (msg != null && msg.projectId() != null && msg.payloadJson() != null) {
                    try {
                        RealtimeStreamEvent parsed = this.objectMapper.readValue(msg.payloadJson(), RealtimeStreamEvent.class);
                        deliverLocally(msg.projectId(), parsed);
                    } catch (Exception ex) {
                        log.debug("Ignoring malformed cross-instance SSE message: {}", ex.getMessage());
                    }
                }
            });
        }
    }

    @Override
    public AutoCloseable subscribe(UUID projectId, UUID actingUserId, Consumer<RealtimeStreamEvent> consumer) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_PROJECT);
        Set<SubscriberRegistration> set = projectSubscribers.computeIfAbsent(projectId, ignored -> new CopyOnWriteArraySet<>());
        if (set.size() >= properties.getMaxConnectionsPerProject()) {
            throw new RateLimitExceededException("Maximum SSE connections reached for project", 30);
        }
        long userCount = set.stream().filter(s -> s.userId().equals(actingUserId)).count();
        if (userCount >= properties.getMaxConnectionsPerUser()) {
            throw new RateLimitExceededException("Maximum concurrent SSE streams reached for user", 15);
        }

        SubscriberRegistration registration = new SubscriberRegistration(UUID.randomUUID(), projectId, actingUserId, consumer, () -> {});
        set.add(registration);
        return () -> unregister(registration);
    }

    public SseEmitter openEmitter(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_PROJECT);
        if (!properties.isEnabled()) {
            throw new RateLimitExceededException("SSE streaming is currently disabled", 60);
        }
        Set<SubscriberRegistration> set = projectSubscribers.computeIfAbsent(projectId, ignored -> new CopyOnWriteArraySet<>());
        if (set.size() >= properties.getMaxConnectionsPerProject()) {
            throw new RateLimitExceededException("Maximum SSE connections reached for project", 30);
        }
        long userCount = set.stream().filter(s -> s.userId().equals(actingUserId)).count();
        if (userCount >= properties.getMaxConnectionsPerUser()) {
            throw new RateLimitExceededException("Maximum concurrent SSE streams reached for user", 15);
        }

        SseEmitter emitter = new SseEmitter(properties.getEmitterTimeout().toMillis());
        SubscriberRegistration reg = new SubscriberRegistration(
                UUID.randomUUID(),
                projectId,
                actingUserId,
                event -> dispatchToEmitter(emitter, projectId, event),
                emitter::complete
        );
        set.add(reg);
        emitter.onCompletion(() -> unregister(reg));
        emitter.onTimeout(() -> {
            unregister(reg);
            emitter.complete();
        });
        emitter.onError(ex -> unregister(reg));

        try {
            emitter.send(SseEmitter.event()
                    .name("CONNECTED")
                    .id(UUID.randomUUID().toString())
                    .data(Map.of("projectId", projectId.toString(), "connectedAt", Instant.now().toString())));
        } catch (IOException ex) {
            unregister(reg);
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    @Override
    public void publishProjectEvent(UUID projectId, RealtimeStreamEvent event) {
        if (projectId == null || event == null) {
            return;
        }
        if (crossInstanceBus != null && objectMapper != null) {
            try {
                String json = objectMapper.writeValueAsString(event);
                crossInstanceBus.publish(new RealtimeFanOutMessage(projectId, event.eventType(), json, instanceId));
                return;
            } catch (Exception ex) {
                log.debug("Cross-instance SSE fan-out fallback to local delivery: {}", ex.getMessage());
            }
        }
        deliverLocally(projectId, event);
    }

    private void deliverLocally(UUID projectId, RealtimeStreamEvent event) {
        Set<SubscriberRegistration> set = projectSubscribers.get(projectId);
        if (set == null || set.isEmpty()) {
            return;
        }
        // Targeted inbox events are filtered strictly to recipient user if specified
        String targetedRecipient = event.data() != null && event.data().get("recipientUserId") != null
                ? event.data().get("recipientUserId").toString()
                : null;

        for (SubscriberRegistration reg : set) {
            if (targetedRecipient != null && !targetedRecipient.equals(reg.userId().toString())) {
                continue;
            }
            try {
                reg.consumer().accept(event);
            } catch (Exception ex) {
                log.debug("Removing broken SSE subscriber projectId={} userId={}", projectId, reg.userId());
                unregister(reg);
                safeClose(reg);
            }
        }
    }

    public void closeAllConnections() {
        for (Set<SubscriberRegistration> set : projectSubscribers.values()) {
            for (SubscriberRegistration reg : set) {
                unregister(reg);
                safeClose(reg);
            }
        }
    }

    @Scheduled(fixedDelayString = "${incidentiq.sse.heartbeat-interval:20s}")
    public void sendHeartbeatsAndRevalidateMemberships() {
        if (!properties.isEnabled() || projectSubscribers.isEmpty()) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        boolean checkMembership = (nowMs - lastMembershipSweepMs) >= properties.getMembershipCheckInterval().toMillis();
        if (checkMembership) {
            lastMembershipSweepMs = nowMs;
        }

        RealtimeStreamEvent heartbeat = new RealtimeStreamEvent(
                UUID.randomUUID().toString(),
                "HEARTBEAT",
                null,
                null,
                "STREAM",
                null,
                "LOW",
                "keepalive",
                Instant.now(),
                Map.of("ts", nowMs)
        );

        for (Map.Entry<UUID, Set<SubscriberRegistration>> entry : projectSubscribers.entrySet()) {
            UUID projectId = entry.getKey();
            for (SubscriberRegistration reg : entry.getValue()) {
                if (checkMembership && projectAccessPort.findMemberRole(projectId, reg.userId()).isEmpty()) {
                    unregister(reg);
                    safeClose(reg);
                    continue;
                }
                try {
                    reg.consumer().accept(heartbeat);
                } catch (Exception ex) {
                    unregister(reg);
                    safeClose(reg);
                }
            }
        }
    }

    public int activeConnectionCount(UUID projectId) {
        Set<SubscriberRegistration> set = projectSubscribers.get(projectId);
        return set == null ? 0 : set.size();
    }

    private void dispatchToEmitter(SseEmitter emitter, UUID projectId, RealtimeStreamEvent event) {
        try {
            if ("HEARTBEAT".equals(event.eventType())) {
                emitter.send(SseEmitter.event().comment("heartbeat"));
                return;
            }
            emitter.send(SseEmitter.event()
                    .name(event.eventType())
                    .id(event.eventId())
                    .data(event));
        } catch (IOException ex) {
            throw new IllegalStateException("SSE send failed for project " + projectId, ex);
        }
    }

    private void unregister(SubscriberRegistration reg) {
        Set<SubscriberRegistration> set = projectSubscribers.get(reg.projectId());
        if (set != null) {
            set.remove(reg);
            if (set.isEmpty()) {
                projectSubscribers.remove(reg.projectId(), set);
            }
        }
    }

    private void safeClose(SubscriberRegistration reg) {
        try {
            reg.closer().run();
        } catch (Exception ignored) {
        }
    }

    private record SubscriberRegistration(
            UUID registrationId,
            UUID projectId,
            UUID userId,
            Consumer<RealtimeStreamEvent> consumer,
            Runnable closer
    ) {
    }
}
