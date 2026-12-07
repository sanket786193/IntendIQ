package com.incidentiq.notification.application.port.in;

import com.incidentiq.notification.domain.model.NotificationTriggerEvent;

public interface ProcessNotificationEventUseCase {

    int processTriggerEvent(NotificationTriggerEvent event);
}
