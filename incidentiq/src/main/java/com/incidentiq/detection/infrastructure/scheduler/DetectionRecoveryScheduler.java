package com.incidentiq.detection.infrastructure.scheduler;

import com.incidentiq.detection.application.port.in.EvaluateDetectionRecoveryUseCase;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "incidentiq.detection", name = {"enabled", "recovery.enabled"}, havingValue = "true")
public class DetectionRecoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(DetectionRecoveryScheduler.class);

    private final EvaluateDetectionRecoveryUseCase recoveryUseCase;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public DetectionRecoveryScheduler(EvaluateDetectionRecoveryUseCase recoveryUseCase) {
        this.recoveryUseCase = recoveryUseCase;
    }

    @Scheduled(fixedDelayString = "${incidentiq.detection.recovery.evaluation-interval:30s}")
    public void evaluateRecoveries() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            int recovered = recoveryUseCase.evaluateActiveRecoveries();
            if (recovered > 0) {
                log.info("Detection recovery scheduler marked {} episode(s) RECOVERED", recovered);
            }
        } finally {
            running.set(false);
        }
    }
}
