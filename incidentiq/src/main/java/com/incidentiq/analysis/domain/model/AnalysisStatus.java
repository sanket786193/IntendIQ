package com.incidentiq.analysis.domain.model;

import java.util.Locale;

public enum AnalysisStatus {
    HYPOTHESES_AVAILABLE,
    INSUFFICIENT_EVIDENCE;

    public static AnalysisStatus fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("analysisStatus must not be blank");
        }
        return AnalysisStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }
}
