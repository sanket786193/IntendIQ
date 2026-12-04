package com.incidentiq.ingestion.domain.service.validation;

import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import com.incidentiq.ingestion.domain.service.RawLogInput;
import java.time.Instant;
import java.util.List;

/**
 * Ordered Chain-of-Responsibility runner for log event validation rules.
 */
public class LogValidationChain {

    private final List<LogValidationRule> rules;

    public LogValidationChain(List<LogValidationRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static LogValidationChain defaultChain() {
        return new LogValidationChain(List.of(
                new EventIdValidator(),
                new LogLevelValidator(),
                new MessageValidator(),
                new TimestampValidator(),
                new TraceContextValidator(),
                new StackTraceValidator(),
                new AttributesValidator()
        ));
    }

    public void validate(RawLogInput input, IngestionValidationLimits limits, Instant now) {
        for (LogValidationRule rule : rules) {
            rule.validate(input, limits, now);
        }
    }
}
