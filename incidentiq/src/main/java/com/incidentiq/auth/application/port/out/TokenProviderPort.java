package com.incidentiq.auth.application.port.out;

import com.incidentiq.user.domain.model.User;
import java.time.Duration;

/**
 * Outbound port isolating JWT access token generation and opaque refresh token creation/hashing.
 */
public interface TokenProviderPort {

    String generateAccessToken(User user);

    long getAccessTokenExpirationSeconds();

    Duration getRefreshTokenExpiration();

    String generateOpaqueRefreshToken();

    String hashRefreshToken(String rawRefreshToken);
}
