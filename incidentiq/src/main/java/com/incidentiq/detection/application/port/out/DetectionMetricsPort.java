package com.incidentiq.detection.application.port.out;

import java.time.Duration;

public interface DetectionMetricsPort {

    void recordEventReceived();

    void recordEventProcessed();

    void recordEventDuplicate();

    void recordEventLate();

    void recordEventRejected();

    void recordRuleEvaluated();

    void recordRuleTriggered();

    void recordRuleEvaluationDuration(Duration duration);

    void recordCandidateCreated();

    void recordCandidateUpdated();

    void recordCandidateSuppressed();

    void recordEpisodeRecovered();

    void recordProcessingDuration(Duration duration);

    void recordProcessingFailure();
}
