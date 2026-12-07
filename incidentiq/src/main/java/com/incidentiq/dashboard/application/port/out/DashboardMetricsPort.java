package com.incidentiq.dashboard.application.port.out;

import java.time.Duration;

public interface DashboardMetricsPort {

    void recordDashboardQuery(String endpoint, Duration duration);
}
