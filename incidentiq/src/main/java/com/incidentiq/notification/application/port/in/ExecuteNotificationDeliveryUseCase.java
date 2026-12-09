package com.incidentiq.notification.application.port.in;

import java.util.UUID;

public interface ExecuteNotificationDeliveryUseCase {

    int processPendingBatch(String workerId);

    boolean executeDeliveryById(UUID deliveryId, String workerId);

    int recoverExpiredLeases();
}
