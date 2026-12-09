package com.incidentiq.notification.application.port.out;

import java.time.Duration;

public interface NotificationMetricsPort {

    void recordNotificationCreated(String eventType);

    void recordDeliveryEnqueued(String channel);

    void recordDeliverySuppressed(String channel);

    void recordDeliverySent(String channel, Duration duration);

    void recordDeliveryFailed(String channel, String errorCode);

    void recordDeliveryDeadLetter(String channel);
}
