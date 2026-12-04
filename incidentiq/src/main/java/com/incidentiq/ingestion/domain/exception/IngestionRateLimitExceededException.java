package com.incidentiq.ingestion.domain.exception;

import com.incidentiq.common.exception.RateLimitExceededException;

public class IngestionRateLimitExceededException extends RateLimitExceededException {

    public IngestionRateLimitExceededException(String message, long retryAfterSeconds) {
        super(message, retryAfterSeconds);
    }
}
