package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.exception.InvalidLogEventException;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;

public class MessageValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        String message = input.message();
        if (message == null || message.isBlank()) {
            throw new InvalidLogEventException("INVALID_MESSAGE", "Log message must not be blank");
        }
        if (message.length() > limits.maxMessageLength()) {
            throw new InvalidLogEventException(
                    "MESSAGE_TOO_LARGE",
                    "Log message exceeds maximum length of " + limits.maxMessageLength() + " characters"
            );
        }
    }
}
