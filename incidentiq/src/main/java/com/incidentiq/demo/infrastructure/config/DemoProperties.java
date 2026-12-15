package com.incidentiq.demo.infrastructure.config;

import com.incidentiq.demo.application.port.out.DemoConfigPort;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "incidentiq.demo")
public class DemoProperties implements DemoConfigPort {

    private boolean enabled = false;
    private Duration sessionTtl = Duration.ofMinutes(30);
    private int maxActiveSessions = 100;
    private int maxSimulationsPerSession = 12;
    private int maxAiAnalysesPerSession = 5;
    private int simulationsPerMinute = 6;
    private int sessionsPerHourPerIp = 20;

    @Override public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    @Override public Duration sessionTtl() { return sessionTtl; }
    public void setSessionTtl(Duration sessionTtl) { this.sessionTtl = sessionTtl; }
    @Override public int maxActiveSessions() { return maxActiveSessions; }
    public void setMaxActiveSessions(int maxActiveSessions) { this.maxActiveSessions = maxActiveSessions; }
    @Override public int maxSimulationsPerSession() { return maxSimulationsPerSession; }
    public void setMaxSimulationsPerSession(int maxSimulationsPerSession) { this.maxSimulationsPerSession = maxSimulationsPerSession; }
    @Override public int maxAiAnalysesPerSession() { return maxAiAnalysesPerSession; }
    public void setMaxAiAnalysesPerSession(int maxAiAnalysesPerSession) { this.maxAiAnalysesPerSession = maxAiAnalysesPerSession; }
    @Override public int simulationsPerMinute() { return simulationsPerMinute; }
    public void setSimulationsPerMinute(int simulationsPerMinute) { this.simulationsPerMinute = simulationsPerMinute; }
    @Override public int sessionsPerHourPerIp() { return sessionsPerHourPerIp; }
    public void setSessionsPerHourPerIp(int sessionsPerHourPerIp) { this.sessionsPerHourPerIp = sessionsPerHourPerIp; }
}
