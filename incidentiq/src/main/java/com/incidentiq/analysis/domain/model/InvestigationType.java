package com.incidentiq.analysis.domain.model;

import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import java.util.Locale;

public enum InvestigationType {
    ROOT_CAUSE_ANALYSIS,
    REANALYSIS,
    SUMMARY_ONLY;

    public static InvestigationType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return ROOT_CAUSE_ANALYSIS;
        }
        try {
            return InvestigationType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidAnalysisInputException("Unsupported investigationType: " + raw);
        }
    }
}
