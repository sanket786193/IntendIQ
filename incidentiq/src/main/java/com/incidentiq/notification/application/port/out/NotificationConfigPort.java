package com.incidentiq.notification.application.port.out;

import java.time.Duration;

public interface NotificationConfigPort {

    boolean isNotificationsEnabled();

    String appBaseUrl();

    String consumerGroupId();

    int consumerConcurrency();

    boolean isEmailEnabled();

    boolean isSlackEnabled();

    boolean isWebhookEnabled();

    boolean isWebhookAllowPrivateTargets();

    Duration webhookTimeout();

    Duration slackTimeout();

    Duration emailTimeout();

    int maxConcurrentDeliveryWorkers();

    Duration deliveryPollInterval();

    Duration deliveryLeaseDuration();

    int deliveryMaxAttempts();

    Duration deliveryInitialBackoff();

    Duration deliveryMaxBackoff();
}
