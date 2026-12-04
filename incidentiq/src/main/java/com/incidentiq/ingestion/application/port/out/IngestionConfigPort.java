package com.incidentiq.ingestion.application.port.out;

import com.incidentiq.ingestion.domain.service.IngestionValidationLimits;
import java.time.Duration;
import java.util.Set;

public interface IngestionConfigPort {

    boolean isEnabled();

    int maxBatchSize();

    IngestionValidationLimits validationLimits();

    Set<String> extraSensitiveKeys();

    Duration maxKeywordSearchRange();
}
