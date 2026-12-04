package com.incidentiq.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.security.config.SecurityProperties;
import com.incidentiq.security.ratelimit.InMemoryAuthRateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class InMemoryAuthRateLimiterTest {

    @Test
    void enforcesFailedLoginLimitAndResetsAfterWindowExpiry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-03T12:00:00Z"));
        SecurityProperties properties = new SecurityProperties();
        properties.getRateLimit().setWindow(Duration.ofMinutes(5));
        properties.getRateLimit().setFailedLoginLimit(2);
        properties.getRateLimit().setLoginPerIpLimit(100);
        properties.getRateLimit().setLoginPerEmailLimit(100);

        InMemoryAuthRateLimiter limiter = new InMemoryAuthRateLimiter(properties, clock);

        limiter.checkLogin("10.0.0.1", "user@example.com");
        limiter.recordFailedLogin("10.0.0.1", "user@example.com");
        limiter.recordFailedLogin("10.0.0.1", "user@example.com");

        assertThatThrownBy(() -> limiter.checkLogin("10.0.0.1", "user@example.com"))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> assertThat(((RateLimitExceededException) ex).getRetryAfterSeconds()).isPositive());

        // Advance past window expiry: account is NOT permanently locked out.
        clock.advance(Duration.ofMinutes(6));
        limiter.checkLogin("10.0.0.1", "user@example.com");
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration duration) {
            this.current = this.current.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
