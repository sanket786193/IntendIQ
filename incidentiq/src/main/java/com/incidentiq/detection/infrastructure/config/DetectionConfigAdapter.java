package com.incidentiq.detection.infrastructure.config;

import com.incidentiq.detection.application.port.out.DetectionConfigPort;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class DetectionConfigAdapter implements DetectionConfigPort {

    private final DetectionProperties properties;

    public DetectionConfigAdapter(DetectionProperties properties) {
        this.properties = properties;
    }

    @Override public boolean isEnabled() { return properties.isEnabled(); }
    @Override public String consumerGroupId() { return properties.getConsumer().getGroupId(); }
    @Override public Duration allowedLateness() { return properties.getEventTime().getAllowedLateness(); }
    @Override public int maxRulesPerProject() { return properties.getLimits().getMaxRulesPerProject(); }
    @Override public Duration maxWindowDuration() { return properties.getLimits().getMaxWindowDuration(); }
    @Override public Duration maxCooldownDuration() { return properties.getLimits().getMaxCooldownDuration(); }
    @Override public int maxActiveGroupsPerRule() { return properties.getLimits().getMaxActiveGroupsPerRule(); }
    @Override public int maxEvidencePerCandidate() { return properties.getLimits().getMaxEvidencePerCandidate(); }
    @Override public Duration observationRetention() { return properties.getRetention().getObservationRetention(); }
    @Override public int retentionCleanupBatchSize() { return properties.getRetention().getCleanupBatchSize(); }
    @Override public Duration simulationMaxDuration() { return properties.getSimulation().getMaxDuration(); }
    @Override public int simulationMaxEvents() { return properties.getSimulation().getMaxEvents(); }
}
