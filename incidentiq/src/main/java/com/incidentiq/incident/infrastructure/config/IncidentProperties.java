package com.incidentiq.incident.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.incident")
public class IncidentProperties {

    private boolean enabled = true;

    @Valid
    private final Consumer consumer = new Consumer();

    @Valid
    private final Limits limits = new Limits();

    @Valid
    private final Reporting reporting = new Reporting();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Consumer getConsumer() {
        return consumer;
    }

    public Limits getLimits() {
        return limits;
    }

    public Reporting getReporting() {
        return reporting;
    }

    public static class Consumer {
        @NotBlank
        private String groupId = "incidentiq-incident-management-v1";
        @Min(1)
        @Max(32)
        private int concurrency = 3;

        public String getGroupId() { return groupId; }
        public void setGroupId(String groupId) { this.groupId = groupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    }

    public static class Limits {
        @Min(50)
        @Max(500)
        private int maxTitleLength = 255;
        @Min(500)
        @Max(50000)
        private int maxDescriptionLength = 10000;
        @Min(200)
        @Max(20000)
        private int maxCommentLength = 5000;
        @Min(10)
        @Max(1000)
        private int maxEvidencePerIncident = 100;
        @Min(10)
        @Max(500)
        private int maxPageSize = 200;

        public int getMaxTitleLength() { return maxTitleLength; }
        public void setMaxTitleLength(int maxTitleLength) { this.maxTitleLength = maxTitleLength; }
        public int getMaxDescriptionLength() { return maxDescriptionLength; }
        public void setMaxDescriptionLength(int maxDescriptionLength) { this.maxDescriptionLength = maxDescriptionLength; }
        public int getMaxCommentLength() { return maxCommentLength; }
        public void setMaxCommentLength(int maxCommentLength) { this.maxCommentLength = maxCommentLength; }
        public int getMaxEvidencePerIncident() { return maxEvidencePerIncident; }
        public void setMaxEvidencePerIncident(int maxEvidencePerIncident) { this.maxEvidencePerIncident = maxEvidencePerIncident; }
        public int getMaxPageSize() { return maxPageSize; }
        public void setMaxPageSize(int maxPageSize) { this.maxPageSize = maxPageSize; }
    }

    public static class Reporting {
        @Min(1)
        @Max(365)
        private int defaultPeriodDays = 30;
        @Min(1)
        @Max(730)
        private int maxPeriodDays = 365;

        public int getDefaultPeriodDays() { return defaultPeriodDays; }
        public void setDefaultPeriodDays(int defaultPeriodDays) { this.defaultPeriodDays = defaultPeriodDays; }
        public int getMaxPeriodDays() { return maxPeriodDays; }
        public void setMaxPeriodDays(int maxPeriodDays) { this.maxPeriodDays = maxPeriodDays; }
    }
}
