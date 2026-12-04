package com.incidentiq.auth.application.result;

import com.incidentiq.auth.domain.model.TokenPair;

public record AuthTokensResult(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
    public static AuthTokensResult from(TokenPair pair) {
        return new AuthTokensResult(
                pair.accessToken(),
                pair.refreshToken(),
                pair.tokenType(),
                pair.expiresIn()
        );
    }

    @Override
    public String toString() {
        return "AuthTokensResult{tokenType='" + tokenType + "', expiresIn=" + expiresIn + "}";
    }
}
