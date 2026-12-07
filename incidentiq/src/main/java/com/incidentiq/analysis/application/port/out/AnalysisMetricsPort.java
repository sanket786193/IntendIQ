package com.incidentiq.analysis.application.port.out;

import java.time.Duration;

public interface AnalysisMetricsPort {

    void recordJobCreated(String triggerType);

    void recordJobCompleted(String provider, Duration queueDelay, Duration totalDuration);

    void recordJobFailed(String provider, String failureCode);

    void recordJobCancelled();

    void recordJobRetried(String provider);

    void recordProviderRequest(String provider);

    void recordProviderFailure(String provider, String failureCode);

    void recordProviderTimeout(String provider);

    void recordProviderDuration(String provider, Duration duration);

    void recordContextBuilt(Duration duration, boolean truncated, int evidenceCount);

    void recordResponseInvalid();

    void recordResponseValidationDuration(Duration duration);

    void recordInvalidEvidenceReferences(int count);

    void recordTokens(String provider, long inputTokens, long outputTokens);

    void recordToolCalls(String provider, int count);

    void recordFeedbackSubmitted(String feedbackType);
}
