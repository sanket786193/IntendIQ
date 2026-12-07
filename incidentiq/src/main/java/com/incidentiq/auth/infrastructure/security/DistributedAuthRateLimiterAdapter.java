package com.incidentiq.auth.infrastructure.security;

import com.incidentiq.auth.application.port.out.AuthRateLimiterPort;
import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import com.incidentiq.security.config.SecurityProperties;
import com.incidentiq.security.ratelimit.InMemoryAuthRateLimiter;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Primary distributed authentication rate limiter backed by Redis Token Bucket
 * when Redis is enabled, with clean delegation to the bounded in-memory limiter in single-node/test mode.
 */
@Primary
@Component
public class DistributedAuthRateLimiterAdapter implements AuthRateLimiterPort {

    private final InMemoryAuthRateLimiter localDelegate;
    private final DistributedRateLimiterPort distributedLimiter;
    private final SecurityProperties securityProperties;
    private final ReliabilityProperties reliabilityProperties;

    public DistributedAuthRateLimiterAdapter(
            InMemoryAuthRateLimiter localDelegate,
            DistributedRateLimiterPort distributedLimiter,
            SecurityProperties securityProperties,
            ReliabilityProperties reliabilityProperties
    ) {
        this.localDelegate = localDelegate;
        this.distributedLimiter = distributedLimiter;
        this.securityProperties = securityProperties;
        this.reliabilityProperties = reliabilityProperties;
    }

    @Override
    public void checkRegistrationLimit(String clientIp, String normalizedEmail) {
        if (!securityProperties.getRateLimit().isEnabled()) {
            return;
        }
        if (!reliabilityProperties.isRedisEnabled()) {
            localDelegate.checkRegistration(clientIp, normalizedEmail);
            return;
        }
        SecurityProperties.RateLimit cfg = securityProperties.getRateLimit();
        TokenBucketPolicy ipPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.REGISTRATION, Math.max(1, cfg.getRegisterPerIpLimit()), safeWindow(cfg.getWindow()));
        enforce(RateLimitCategory.REGISTRATION, ipPolicy, "reg:ip:" + safeKey(clientIp),
                "Too many registration attempts; please retry later");
        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            enforce(RateLimitCategory.REGISTRATION, ipPolicy, "reg:email:" + hashIdentifier(normalizedEmail),
                    "Too many registration attempts; please retry later");
        }
    }

    @Override
    public void checkLoginLimit(String clientIp, String normalizedEmail) {
        if (!securityProperties.getRateLimit().isEnabled()) {
            return;
        }
        if (!reliabilityProperties.isRedisEnabled()) {
            localDelegate.checkLogin(clientIp, normalizedEmail);
            return;
        }
        SecurityProperties.RateLimit cfg = securityProperties.getRateLimit();
        Duration window = safeWindow(cfg.getWindow());
        TokenBucketPolicy ipPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.LOGIN, Math.max(1, cfg.getLoginPerIpLimit()), window);
        enforce(RateLimitCategory.LOGIN, ipPolicy, "login:ip:" + safeKey(clientIp),
                "Too many login attempts; please retry later");

        if (normalizedEmail != null && !normalizedEmail.isBlank()) {
            TokenBucketPolicy emailPolicy = TokenBucketPolicy.perWindow(
                    RateLimitCategory.LOGIN, Math.max(1, cfg.getLoginPerEmailLimit()), window);
            enforce(RateLimitCategory.LOGIN, emailPolicy, "login:email:" + hashIdentifier(normalizedEmail),
                    "Too many login attempts; please retry later");
        }
        // Preserve per-email failed-login lockout check
        localDelegate.checkLogin(clientIp, normalizedEmail);
    }

    @Override
    public void recordFailedLogin(String clientIp, String normalizedEmail) {
        localDelegate.recordFailedLogin(clientIp, normalizedEmail);
    }

    @Override
    public void resetFailedLogin(String clientIp, String normalizedEmail) {
        localDelegate.resetFailedLogin(clientIp, normalizedEmail);
    }

    @Override
    public void checkRefreshLimit(String clientIp) {
        if (!securityProperties.getRateLimit().isEnabled()) {
            return;
        }
        if (!reliabilityProperties.isRedisEnabled()) {
            localDelegate.checkRefresh(clientIp);
            return;
        }
        SecurityProperties.RateLimit cfg = securityProperties.getRateLimit();
        TokenBucketPolicy refreshPolicy = TokenBucketPolicy.perWindow(
                RateLimitCategory.TOKEN_REFRESH, Math.max(1, cfg.getRefreshPerIpLimit()), safeWindow(cfg.getWindow()));
        enforce(RateLimitCategory.TOKEN_REFRESH, refreshPolicy, "refresh:ip:" + safeKey(clientIp),
                "Too many token refresh attempts; please retry later");
    }

    private void enforce(RateLimitCategory category, TokenBucketPolicy policy, String key, String message) {
        RateLimitDecision decision = distributedLimiter.consume(category, policy, key, 1L);
        if (!decision.allowed()) {
            throw new RateLimitExceededException(message, decision.retryAfterSeconds());
        }
    }

    private Duration safeWindow(Duration window) {
        return (window == null || window.isNegative() || window.isZero()) ? Duration.ofMinutes(15) : window;
    }

    private String safeKey(String raw) {
        return (raw == null || raw.isBlank()) ? "unknown" : raw.trim();
    }

    private String hashIdentifier(String normalizedEmail) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalizedEmail.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 12);
        } catch (Exception ex) {
            return Integer.toHexString(normalizedEmail.hashCode());
        }
    }
}
