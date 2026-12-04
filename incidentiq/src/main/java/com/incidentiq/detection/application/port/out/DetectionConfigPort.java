package com.incidentiq.detection.application.port.out;

import java.time.Duration;

public interface DetectionConfigPort {

    boolean isEnabled();

    String consumerGroupId();

    Duration allowedLateness();

    int maxRulesPerProject();

    Duration maxWindowDuration();

    Duration maxCooldownDuration();

    int maxActiveGroupsPerRule();

    int maxEvidencePerCandidate();

    Duration observationRetention();

    int retentionCleanupBatchSize();

    Duration simulationMaxDuration();

    int simulationMaxEvents();
}
