package com.incidentiq.auth.application.port.out;

/**
 * Outbound port for authentication rate limiting.
 * Designed so the single-instance in-memory limiter can be replaced by a Redis-backed
 * distributed limiter in a future phase without altering application use cases.
 */
public interface AuthRateLimiterPort {

    void checkRegistrationLimit(String clientIp, String normalizedEmail);

    void checkLoginLimit(String clientIp, String normalizedEmail);

    void recordFailedLogin(String clientIp, String normalizedEmail);

    void resetFailedLogin(String clientIp, String normalizedEmail);

    void checkRefreshLimit(String clientIp);
}
