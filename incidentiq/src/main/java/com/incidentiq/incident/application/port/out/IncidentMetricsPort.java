package com.incidentiq.incident.application.port.out;

import java.time.Duration;

public interface IncidentMetricsPort {

    void recordCreated(String source);

    void recordAcknowledged(Duration timeToAcknowledge);

    void recordAssigned();

    void recordMitigated();

    void recordResolved(Duration timeToResolve);

    void recordReopened();

    void recordMerged();

    void recordTransitionFailure();

    void recordConcurrencyConflict();

    void recordProcessingDuration(Duration duration);
}
