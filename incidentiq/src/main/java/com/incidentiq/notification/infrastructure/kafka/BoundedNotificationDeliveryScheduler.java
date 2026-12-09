package com.incidentiq.notification.infrastructure.kafka;

import com.incidentiq.notification.application.port.in.ExecuteNotificationDeliveryUseCase;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "incidentiq.notification", name = "enabled", havingValue = "true")
public class BoundedNotificationDeliveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(BoundedNotificationDeliveryScheduler.class);
    private final ExecuteNotificationDeliveryUseCase deliveryUseCase;
    private final NotificationConfigPort config;
    private final AsyncTaskExecutor executor;
    private final String workerId = "notif-worker-" + ProcessHandle.current().pid();

    public BoundedNotificationDeliveryScheduler(
            ExecuteNotificationDeliveryUseCase deliveryUseCase,
            NotificationConfigPort config,
            @Qualifier("notificationDeliveryWorkerExecutor") AsyncTaskExecutor executor
    ) {
        this.deliveryUseCase = deliveryUseCase;
        this.config = config;
        this.executor = executor;
    }

    @Scheduled(fixedDelayString = "${incidentiq.notification.delivery.poll-interval:2s}")
    public void pollDeliveries() {
        if (!config.isNotificationsEnabled()) {
            return;
        }
        executor.execute(() -> {
            try {
                deliveryUseCase.processPendingBatch(workerId);
            } catch (Exception ex) {
                log.warn("Notification delivery poll error: {}", ex.getMessage());
            }
        });
    }

    @Scheduled(fixedDelayString = "${incidentiq.notification.delivery.lease-duration:60s}")
    public void recoverExpiredLeases() {
        if (!config.isNotificationsEnabled()) {
            return;
        }
        try {
            deliveryUseCase.recoverExpiredLeases();
        } catch (Exception ex) {
            log.warn("Notification lease recovery error: {}", ex.getMessage());
        }
    }
}
