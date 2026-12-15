package com.incidentiq.demo.infrastructure.scheduler;

import com.incidentiq.demo.application.port.in.DemoSessionUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "incidentiq.demo", name = "enabled", havingValue = "true")
public class DemoCleanupScheduler {

    private final DemoSessionUseCase demoUseCase;

    public DemoCleanupScheduler(DemoSessionUseCase demoUseCase) {
        this.demoUseCase = demoUseCase;
    }

    @Scheduled(fixedDelayString = "PT5M")
    public void cleanupExpiredDemoSessions() {
        demoUseCase.purgeExpiredSessions();
    }
}
