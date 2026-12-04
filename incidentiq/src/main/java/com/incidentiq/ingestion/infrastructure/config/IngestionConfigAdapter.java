package com.incidentiq.ingestion.infrastructure.config;

import com.incidentiq.ingestion.application.port.out.IngestionConfigPort;
import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import java.time.Duration;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class IngestionConfigAdapter implements IngestionConfigPort {

    private final IngestionProperties properties;

    public IngestionConfigAdapter(IngestionProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public int maxBatchSize() {
        return properties.getMaxBatchSize();
    }

    @Override
    public IngestionValidationLimits validationLimits() {
        return new IngestionValidationLimits(
                properties.getMaxMessageLength(),
                properties.getMaxStackTraceLength(),
                properties.getMaxAttributesBytes(),
                properties.getMaxAttributeCount(),
                properties.getMaxAttributeDepth(),
                properties.getMaxFutureSkew(),
                properties.getMaxPastAge()
        );
    }

    @Override
    public Set<String> extraSensitiveKeys() {
        return Set.copyOf(properties.getExtraSensitiveKeys());
    }

    @Override
    public Duration maxKeywordSearchRange() {
        return properties.getMaxKeywordSearchRange();
    }
}
