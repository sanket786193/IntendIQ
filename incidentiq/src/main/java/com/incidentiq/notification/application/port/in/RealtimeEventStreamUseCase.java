package com.incidentiq.notification.application.port.in;

import com.incidentiq.notification.application.port.out.RealtimeStreamPort.RealtimeStreamEvent;
import java.util.UUID;
import java.util.function.Consumer;

public interface RealtimeEventStreamUseCase {

    AutoCloseable subscribe(UUID projectId, UUID actingUserId, Consumer<RealtimeStreamEvent> consumer);
}
