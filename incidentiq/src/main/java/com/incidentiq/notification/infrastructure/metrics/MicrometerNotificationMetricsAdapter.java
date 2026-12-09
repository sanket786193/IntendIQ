package com.incidentiq.notification.infrastructure.metrics;

import com.incidentiq.notification.application.port.out.NotificationMetricsPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class MicrometerNotificationMetricsAdapter implements NotificationMetricsPort {

    private final MeterRegistry registry;

    public MicrometerNotificationMetricsAdapter(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void recordNotificationCreated(String eventType) {
        registry.counter("incidentiq.notifications.created.total", "eventType", safe(eventType)).increment();
    }

    @Override
    public void recordDeliveryEnqueued(String channel) {
        registry.counter("incidentiq.notifications.deliveries.enqueued.total", "channel", safe(channel)).increment();
    }

    @Override
    public void recordDeliverySuppressed(String channel) {
        registry.counter("incidentiq.notifications.suppressed.total", "channel", safe(channel)).increment();
    }

    @Override
    public void recordDeliverySent(String channel, Duration duration) {
        registry.counter("incidentiq.notifications.deliveries.sent.total", "channel", safe(channel)).increment();
        Timer.builder("incidentiq.notifications.delivery.duration")
                .tag("channel", safe(channel))
                .register(registry)
                .record(duration);
    }

    @Override
    public void recordDeliveryFailed(String channel, String errorCode) {
        registry.counter("incidentiq.notifications.deliveries.failed.total",
                "channel", safe(channel), "errorCode", safe(errorCode)).increment();
    }

    @Override
    public void recordDeliveryDeadLetter(String channel) {
        registry.counter("incidentiq.notifications.deliveries.dlq.total", "channel", safe(channel)).increment();
    }

    private String safe(String v) {
        return (v == null || v.isBlank()) ? "UNKNOWN" : v;
    }
}
