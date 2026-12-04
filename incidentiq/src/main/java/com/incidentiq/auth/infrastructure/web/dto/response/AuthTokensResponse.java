package com.incidentiq.auth.infrastructure.web.dto.response;

import com.incidentiq.auth.application.result.AuthTokensResult;

public record AuthTokensResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
    public static AuthTokensResponse from(AuthTokensResult result) {
        return new AuthTokensResponse(
                result.accessToken(),
                result.refreshToken(),
                result.tokenType(),
                result.expiresIn()
        );
    }

    @Override
    public String toString() {
        return "AuthTokensResponse{tokenType='" + tokenType + "', expiresIn=" + expiresIn + "}";
    }
}
