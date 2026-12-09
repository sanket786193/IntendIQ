package com.incidentiq.notification.application.port.out;

import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;

public interface NotificationChannelSenderPort {

    boolean supports(NotificationChannel channel);

    ChannelSendOutcome send(
            NotificationDelivery delivery,
            String decryptedDestination,
            ProjectNotificationIntegration integration
    );

    record ChannelSendOutcome(boolean delivered, String providerReference, String sanitizedDetail) {
    }
}
