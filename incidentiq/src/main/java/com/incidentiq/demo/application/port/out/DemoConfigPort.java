package com.incidentiq.demo.application.port.out;

import java.time.Duration;

public interface DemoConfigPort {
    boolean isEnabled();
    Duration sessionTtl();
    int maxActiveSessions();
    int maxSimulationsPerSession();
    int maxAiAnalysesPerSession();
    int simulationsPerMinute();
    int sessionsPerHourPerIp();
}
