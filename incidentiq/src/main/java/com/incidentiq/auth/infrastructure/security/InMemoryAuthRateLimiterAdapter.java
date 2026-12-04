package com.incidentiq.auth.infrastructure.security;

import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.security.ratelimit.InMemoryAuthRateLimiter;
import org.springframework.stereotype.Component;

@Component
public class InMemoryAuthRateLimiterAdapter implements AuthRateLimiterPort {

    private final InMemoryAuthRateLimiter delegate;

    public InMemoryAuthRateLimiterAdapter(InMemoryAuthRateLimiter delegate) {
        this.delegate = delegate;
    }

    @Override
    public void checkRegistrationLimit(String clientIp, String normalizedEmail) {
        delegate.checkRegistration(clientIp, normalizedEmail);
    }

    @Override
    public void checkLoginLimit(String clientIp, String normalizedEmail) {
        delegate.checkLogin(clientIp, normalizedEmail);
    }

    @Override
    public void recordFailedLogin(String clientIp, String normalizedEmail) {
        delegate.recordFailedLogin(clientIp, normalizedEmail);
    }

    @Override
    public void resetFailedLogin(String clientIp, String normalizedEmail) {
        delegate.resetFailedLogin(clientIp, normalizedEmail);
    }

    @Override
    public void checkRefreshLimit(String clientIp) {
        delegate.checkRefresh(clientIp);
    }
}
