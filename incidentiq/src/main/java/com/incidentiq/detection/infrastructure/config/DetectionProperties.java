package com.incidentiq.detection.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.detection")
public class DetectionProperties {

    private boolean enabled = true;

    @Valid
    private final Consumer consumer = new Consumer();

    @Valid
    private final EventTime eventTime = new EventTime();

    @Valid
    private final Limits limits = new Limits();

    @Valid
    private final Recovery recovery = new Recovery();

    @Valid
    private final Retention retention = new Retention();

    @Valid
    private final Simulation simulation = new Simulation();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Consumer getConsumer() { return consumer; }
    public EventTime getEventTime() { return eventTime; }
    public Limits getLimits() { return limits; }
    public Recovery getRecovery() { return recovery; }
    public Retention getRetention() { return retention; }
    public Simulation getSimulation() { return simulation; }

    public static class Consumer {
        @NotBlank
        private String groupId = "incidentiq-incident-detection-v1";
        @Min(1)
        private int concurrency = 3;

        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    }

    public static class EventTime {
        @NotNull
        private Duration allowedLateness = Duration.ofMinutes(2);

        public Duration getAllowedLateness() { return allowedLateness; }
        public void setAllowedLateness(Duration allowedLateness) { this.allowedLateness = allowedLateness; }
    }

    public static class Limits {
        @Min(1)
        private int maxRulesPerProject = 50;
        @NotNull
        private Duration maxWindowDuration = Duration.ofHours(1);
        @NotNull
        private Duration maxCooldownDuration = Duration.ofHours(24);
        @Min(1)
        private int maxActiveGroupsPerRule = 1000;
        @Min(1)
        private int maxEvidencePerCandidate = 20;

        public int getMaxRulesPerProject() { return maxRulesPerProject; }
        public void setMaxRulesPerProject(int maxRulesPerProject) { this.maxRulesPerProject = maxRulesPerProject; }
        public Duration getMaxWindowDuration() { return maxWindowDuration; }
        public void setMaxWindowDuration(Duration maxWindowDuration) { this.maxWindowDuration = maxWindowDuration; }
        public Duration getMaxCooldownDuration() { return maxCooldownDuration; }
        public void setMaxCooldownDuration(Duration maxCooldownDuration) { this.maxCooldownDuration = maxCooldownDuration; }
        public int getMaxActiveGroupsPerRule() { return maxActiveGroupsPerRule; }
        public void setMaxActiveGroupsPerRule(int maxActiveGroupsPerRule) { this.maxActiveGroupsPerRule = maxActiveGroupsPerRule; }
        public int getMaxEvidencePerCandidate() { return maxEvidencePerCandidate; }
        public void setMaxEvidencePerCandidate(int maxEvidencePerCandidate) { this.maxEvidencePerCandidate = maxEvidencePerCandidate; }
    }

    public static class Recovery {
        private boolean enabled = true;
        @NotNull
        private Duration evaluationInterval = Duration.ofSeconds(30);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public Duration getEvaluationInterval() { return evaluationInterval; }
        public void setEvaluationInterval(Duration evaluationInterval) { this.evaluationInterval = evaluationInterval; }
    }

    public static class Retention {
        private boolean cleanupEnabled = true;
        @NotNull
        private Duration observationRetention = Duration.ofHours(2);
        @Min(10)
        private int cleanupBatchSize = 1000;
        @NotNull
        private Duration cleanupFixedDelay = Duration.ofMinutes(15);

        public boolean isCleanupEnabled() { return cleanupEnabled; }
        public void setCleanupEnabled(boolean cleanupEnabled) { this.cleanupEnabled = cleanupEnabled; }
        public Duration getObservationRetention() { return observationRetention; }
        public void setObservationRetention(Duration observationRetention) { this.observationRetention = observationRetention; }
        public int getCleanupBatchSize() { return cleanupBatchSize; }
        public void setCleanupBatchSize(int cleanupBatchSize) { this.cleanupBatchSize = cleanupBatchSize; }
        public Duration getCleanupFixedDelay() { return cleanupFixedDelay; }
        public void setCleanupFixedDelay(Duration cleanupFixedDelay) { this.cleanupFixedDelay = cleanupFixedDelay; }
    }

    public static class Simulation {
        @NotNull
        private Duration maxDuration = Duration.ofHours(1);
        @Min(1)
        private int maxEvents = 10_000;

        public Duration getMaxDuration() { return maxDuration; }
        public void setMaxDuration(Duration maxDuration) { this.maxDuration = maxDuration; }
        public int getMaxEvents() { return maxEvents; }
        public void setMaxEvents(int maxEvents) { this.maxEvents = maxEvents; }
    }
}
