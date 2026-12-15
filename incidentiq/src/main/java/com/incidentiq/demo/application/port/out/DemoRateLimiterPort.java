package com.incidentiq.demo.application.port.out;

public interface DemoRateLimiterPort {
    void checkSessionCreationAllowed(String clientKey, int maxPerHour);
    void checkSimulationAllowed(String sessionAndClientKey, int maxPerMinute);
}
