package com.incidentiq.monitoring.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "incidentiq.observability")
public class MonitoringProperties {

    private boolean otelEnabled = false;
    private boolean metricsAllowUnauthenticated = false;
    private Duration sloWindow = Duration.ofDays(30);

    public boolean isOtelEnabled() {
        return otelEnabled;
    }

    public void setOtelEnabled(boolean otelEnabled) {
        this.otelEnabled = otelEnabled;
    }

    public boolean isMetricsAllowUnauthenticated() {
        return metricsAllowUnauthenticated;
    }

    public void setMetricsAllowUnauthenticated(boolean metricsAllowUnauthenticated) {
        this.metricsAllowUnauthenticated = metricsAllowUnauthenticated;
    }

    public Duration getSloWindow() {
        return sloWindow;
    }

    public void setSloWindow(Duration sloWindow) {
        this.sloWindow = sloWindow;
    }
}
