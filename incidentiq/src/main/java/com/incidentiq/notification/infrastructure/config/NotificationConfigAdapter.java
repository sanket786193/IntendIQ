package com.incidentiq.notification.infrastructure.config;

import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class NotificationConfigAdapter implements NotificationConfigPort {

    private final NotificationProperties properties;

    public NotificationConfigAdapter(NotificationProperties properties) {
        this.properties = properties;
    }

    @Override public boolean isNotificationsEnabled() { return properties.isEnabled(); }
    @Override public String appBaseUrl() { return properties.getAppBaseUrl(); }
    @Override public String consumerGroupId() { return properties.getConsumer().getGroupId(); }
    @Override public int consumerConcurrency() { return properties.getConsumer().getConcurrency(); }
    @Override public boolean isEmailEnabled() { return properties.getEmail().isEnabled(); }
    @Override public boolean isSlackEnabled() { return properties.getSlack().isEnabled(); }
    @Override public boolean isWebhookEnabled() { return properties.getWebhook().isEnabled(); }
    @Override public boolean isWebhookAllowPrivateTargets() { return properties.getWebhook().isAllowPrivateTargets(); }
    @Override public Duration webhookTimeout() { return properties.getWebhook().getTimeout(); }
    @Override public Duration slackTimeout() { return properties.getSlack().getTimeout(); }
    @Override public Duration emailTimeout() { return properties.getEmail().getTimeout(); }
    @Override public int maxConcurrentDeliveryWorkers() { return properties.getDelivery().getMaxConcurrentWorkers(); }
    @Override public Duration deliveryPollInterval() { return properties.getDelivery().getPollInterval(); }
    @Override public Duration deliveryLeaseDuration() { return properties.getDelivery().getLeaseDuration(); }
    @Override public int deliveryMaxAttempts() { return properties.getDelivery().getMaxAttempts(); }
    @Override public Duration deliveryInitialBackoff() { return properties.getDelivery().getInitialBackoff(); }
    @Override public Duration deliveryMaxBackoff() { return properties.getDelivery().getMaxBackoff(); }
}
