package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.exception.InvalidLogTimestampException;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;
import java.time.format.DateTimeParseException;

public class TimestampValidator implements LogValidationRule {

    @Override
    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        Instant occurredAt = parse(input.occurredAt());
        if (occurredAt.isAfter(now.plus(limits.maxFutureSkew()))) {
            throw new InvalidLogTimestampException("occurredAt exceeds allowed future clock skew");
        }
        if (occurredAt.isBefore(now.minus(limits.maxPastAge()))) {
            throw new InvalidLogTimestampException("occurredAt is older than accepted historical tolerance");
        }
    }

    public static Instant parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidLogTimestampException("occurredAt must not be blank");
        }
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            try {
                return java.time.OffsetDateTime.parse(raw.trim()).toInstant();
            } catch (DateTimeParseException nested) {
                throw new InvalidLogTimestampException("occurredAt must be a valid ISO-8601 UTC/offset timestamp");
            }
        }
    }
}
