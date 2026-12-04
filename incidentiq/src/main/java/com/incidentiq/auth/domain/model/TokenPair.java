package com.incidentiq.auth.domain.model;

/**
 * Issued authentication token pair returned on login and refresh.
 * Must never be logged.
 */
public record TokenPair(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
    public TokenPair(String accessToken, String refreshToken, long expiresIn) {
        this(accessToken, refreshToken, "Bearer", expiresIn);
    }

    @Override
    public String toString() {
        return "TokenPair{tokenType='" + tokenType + "', expiresIn=" + expiresIn + "}";
    }
}
