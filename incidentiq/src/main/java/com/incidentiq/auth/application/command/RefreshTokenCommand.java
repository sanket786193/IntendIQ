package com.incidentiq.auth.application.command;

public record RefreshTokenCommand(
        String refreshToken,
        String clientIp
) {
}
