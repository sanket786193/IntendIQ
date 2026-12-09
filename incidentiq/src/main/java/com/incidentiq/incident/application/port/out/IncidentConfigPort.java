package com.incidentiq.incident.application.port.out;

public interface IncidentConfigPort {

    boolean isEnabled();

    String consumerGroupId();

    int consumerConcurrency();

    int maxTitleLength();

    int maxDescriptionLength();

    int maxCommentLength();

    int maxEvidencePerIncident();

    int maxPageSize();

    int defaultReportingPeriodDays();

    int maxReportingPeriodDays();
}
