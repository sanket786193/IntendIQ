package com.incidentiq.incident.infrastructure.messaging;

import com.incidentiq.detection.domain.event.DetectionEpisodeRecovered;
import com.incidentiq.incident.application.port.in.RecordIncidentDetectionRecoveryUseCase;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listens for {@link DetectionEpisodeRecovered} events emitted by {@code detection}
 * without creating any compile-time cycle from {@code detection} back to {@code incident}.
 */
@Component
public class DetectionEpisodeRecoveryEventListener {

    private final RecordIncidentDetectionRecoveryUseCase recoveryUseCase;

    public DetectionEpisodeRecoveryEventListener(RecordIncidentDetectionRecoveryUseCase recoveryUseCase) {
        this.recoveryUseCase = recoveryUseCase;
    }

    @EventListener
    public void onDetectionEpisodeRecovered(DetectionEpisodeRecovered event) {
        recoveryUseCase.recordDetectionRecovery(
                event.projectId(),
                event.episodeId(),
                event.recoveryReason(),
                event.recoveredAt()
        );
    }
}
