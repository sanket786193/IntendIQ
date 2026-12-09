package com.incidentiq.notification.infrastructure.channel;

import com.incidentiq.notification.application.port.out.NotificationChannelSenderPort;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import org.springframework.stereotype.Component;

@Component
public class InAppNotificationChannelAdapter implements NotificationChannelSenderPort {

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.IN_APP;
    }

    @Override
    public ChannelSendOutcome send(
            NotificationDelivery delivery,
            String decryptedDestination,
            ProjectNotificationIntegration integration
    ) {
        return new ChannelSendOutcome(true, "in-app", "Persisted in notification inbox");
    }
}
