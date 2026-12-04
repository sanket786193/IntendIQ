package com.incidentiq.auth.application.command;

public record LoginCommand(
        String email,
        String password,
        String clientIp
) {
}
