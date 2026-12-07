package com.incidentiq.notification.application.port.out;

import com.incidentiq.notification.domain.model.NotificationDelivery;

public interface NotificationEventPublisherPort {

    void publishRequested(NotificationDelivery delivery, long eventSequence);

    void publishCompleted(NotificationDelivery delivery, long eventSequence);

    void publishFailed(NotificationDelivery delivery, long eventSequence);
}
