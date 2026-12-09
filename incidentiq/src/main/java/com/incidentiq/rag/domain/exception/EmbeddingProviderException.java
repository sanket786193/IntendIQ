package com.incidentiq.rag.domain.exception;

import com.incidentiq.common.exception.ErrorCode;
import java.time.Duration;

public class EmbeddingProviderException extends RagException {

    private final boolean retryable;
    private final String failureCode;
    private final Duration retryAfter;

    public EmbeddingProviderException(
            String failureCode,
            String message,
            boolean retryable,
            Duration retryAfter,
            Throwable cause
    ) {
        super(ErrorCode.SERVICE_UNAVAILABLE, message, cause);
        this.failureCode = failureCode != null ? failureCode : "EMBEDDING_ERROR";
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
