package com.incidentiq.analysis.domain.model;

import java.util.List;

public record InvestigationObservation(
        String description,
        List<String> evidenceIds
) {
    public InvestigationObservation {
        evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
    }
}
