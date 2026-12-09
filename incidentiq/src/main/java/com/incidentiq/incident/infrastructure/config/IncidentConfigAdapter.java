package com.incidentiq.incident.infrastructure.config;

import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import org.springframework.stereotype.Component;

@Component
public class IncidentConfigAdapter implements IncidentConfigPort {

    private final IncidentProperties properties;

    public IncidentConfigAdapter(IncidentProperties properties) {
        this.properties = properties;
    }

    @Override public boolean isEnabled() { return properties.isEnabled(); }
    @Override public String consumerGroupId() { return properties.getConsumer().getGroupId(); }
    @Override public int consumerConcurrency() { return properties.getConsumer().getConcurrency(); }
    @Override public int maxTitleLength() { return properties.getLimits().getMaxTitleLength(); }
    @Override public int maxDescriptionLength() { return properties.getLimits().getMaxDescriptionLength(); }
    @Override public int maxCommentLength() { return properties.getLimits().getMaxCommentLength(); }
    @Override public int maxEvidencePerIncident() { return properties.getLimits().getMaxEvidencePerIncident(); }
    @Override public int maxPageSize() { return properties.getLimits().getMaxPageSize(); }
    @Override public int defaultReportingPeriodDays() { return properties.getReporting().getDefaultPeriodDays(); }
    @Override public int maxReportingPeriodDays() { return properties.getReporting().getMaxPeriodDays(); }
}
