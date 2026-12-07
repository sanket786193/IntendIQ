package com.incidentiq.analysis.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import java.time.Duration;

/**
 * Classifies LLM provider invocation failures into retryable vs permanent categories
 * without leaking raw SDK exceptions or API keys.
 */
public class LlmProviderException extends AnalysisException {

    private final boolean retryable;
    private final String failureCode;
    private final Duration retryAfter;

    public LlmProviderException(
            String failureCode,
            String message,
            boolean retryable,
            Duration retryAfter,
            Throwable cause
    ) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
        this.failureCode = failureCode != null ? failureCode : "PROVIDER_ERROR";
        this.retryable = retryable;
        this.retryAfter = retryAfter;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
