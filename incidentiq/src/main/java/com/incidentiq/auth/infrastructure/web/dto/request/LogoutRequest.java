package com.incidentiq.auth.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record LogoutRequest(
        @Size(max = 512, message = "Refresh token exceeds maximum length")
        String refreshToken
) {
    @Override
    public String toString() {
        return "LogoutRequest{refreshToken='[PROTECTED]'}";
    }
}
