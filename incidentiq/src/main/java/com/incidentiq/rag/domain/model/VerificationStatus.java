package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.util.Locale;

public enum VerificationStatus {
    UNVERIFIED,
    VERIFIED,
    STALE,
    REJECTED;

    public static VerificationStatus fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidRagInputException("verificationStatus must not be blank");
        }
        try {
            return VerificationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRagInputException("Unsupported verificationStatus: " + raw);
        }
    }
}
