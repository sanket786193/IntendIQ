package com.incidentiq.reliability;

import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import com.incidentiq.reliability.infrastructure.ratelimit.ApiRateLimitAndBackpressureFilter;
import com.incidentiq.reliability.infrastructure.ratelimit.TrustedProxyClientIpResolver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReliabilityWebSecuritySliceTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    @Test
    void returns429WithProblemJsonAndRetryAfterWhenRateLimited() throws Exception {
        DistributedRateLimiterPort rateLimiter = mock(DistributedRateLimiterPort.class);
        BackpressurePort backpressure = mock(BackpressurePort.class);
        when(backpressure.evaluateAndAdmit(any()))
                .thenReturn(new BackpressurePort.Decision(true, BackpressurePort.Level.NORMAL, 0, "ok"));
        when(rateLimiter.consume(eq(RateLimitCategory.AI_INVESTIGATION), any(), anyString(), anyLong()))
                .thenReturn(RateLimitDecision.reject(42L, false, "redis_token_bucket"));

        ApiRateLimitAndBackpressureFilter filter = new ApiRateLimitAndBackpressureFilter(
                providerOf(rateLimiter), providerOf(backpressure),
                providerOf(new TrustedProxyClientIpResolver(new ReliabilityProperties())),
                providerOf(new ReliabilityProperties()), providerOf(MAPPER));

        UUID pId = UUID.randomUUID();
        UUID incId = UUID.randomUUID();
        MockHttpServletRequest req = new MockHttpServletRequest(
                "POST", "/api/v1/projects/" + pId + "/incidents/" + incId + "/analyses");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (r, s) -> {
            throw new AssertionError("Filter should short-circuit on 429");
        });

        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("42");
        assertThat(res.getContentType()).contains("application/problem+json");
        assertThat(res.getContentAsString()).contains("RATE_LIMIT_EXCEEDED");
    }

    @Test
    void returns503WhenBackpressureShedsNonCriticalWorkloadOrRedisFailClosed() throws Exception {
        DistributedRateLimiterPort rateLimiter = mock(DistributedRateLimiterPort.class);
        BackpressurePort backpressure = mock(BackpressurePort.class);
        when(backpressure.evaluateAndAdmit(BackpressurePort.WorkClass.RULE_SIMULATION))
                .thenReturn(new BackpressurePort.Decision(false, BackpressurePort.Level.ELEVATED, 5, "Elevated load"));

        ApiRateLimitAndBackpressureFilter filter = new ApiRateLimitAndBackpressureFilter(
                providerOf(rateLimiter), providerOf(backpressure),
                providerOf(new TrustedProxyClientIpResolver(new ReliabilityProperties())),
                providerOf(new ReliabilityProperties()), providerOf(MAPPER));

        MockHttpServletRequest req = new MockHttpServletRequest(
                "POST", "/api/v1/projects/" + UUID.randomUUID() + "/detection-rules/" + UUID.randomUUID() + "/simulate");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, (r, s) -> {
            throw new AssertionError("Should shed before invoking controller");
        });

        assertThat(res.getStatus()).isEqualTo(503);
        assertThat(res.getHeader("Retry-After")).isEqualTo("5");
        assertThat(res.getHeader("X-Backpressure-Level")).isEqualTo("ELEVATED");
        assertThat(res.getContentAsString()).contains("SERVICE_OVERLOADED");

        // Now test FAIL_CLOSED 503 when backpressure allows but Redis fails for AI investigation
        when(backpressure.evaluateAndAdmit(BackpressurePort.WorkClass.AI_INVESTIGATION))
                .thenReturn(new BackpressurePort.Decision(true, BackpressurePort.Level.NORMAL, 0, "ok"));
        when(rateLimiter.consume(eq(RateLimitCategory.AI_INVESTIGATION), any(), anyString(), anyLong()))
                .thenReturn(RateLimitDecision.reject(30L, true, "redis_unavailable_fail_closed"));

        MockHttpServletRequest aiReq = new MockHttpServletRequest(
                "POST", "/api/v1/projects/" + UUID.randomUUID() + "/incidents/" + UUID.randomUUID() + "/analyses");
        MockHttpServletResponse aiRes = new MockHttpServletResponse();
        filter.doFilter(aiReq, aiRes, (r, s) -> {
            throw new AssertionError("Fail-closed AI should reject with 503");
        });
        assertThat(aiRes.getStatus()).isEqualTo(503);
        assertThat(aiRes.getContentAsString()).contains("QUOTA_BACKEND_UNAVAILABLE");

        // Also verify SSE stream route (/events/stream) maps to SSE_CONNECTION / SSE_STREAM
        when(backpressure.evaluateAndAdmit(BackpressurePort.WorkClass.SSE_STREAM))
                .thenReturn(new BackpressurePort.Decision(true, BackpressurePort.Level.NORMAL, 0, "ok"));
        when(rateLimiter.consume(eq(RateLimitCategory.SSE_CONNECTION), any(), anyString(), anyLong()))
                .thenReturn(RateLimitDecision.reject(12L, false, "redis_token_bucket"));
        MockHttpServletRequest sseReq = new MockHttpServletRequest(
                "GET", "/api/v1/projects/" + UUID.randomUUID() + "/events/stream");
        MockHttpServletResponse sseRes = new MockHttpServletResponse();
        filter.doFilter(sseReq, sseRes, (r, s) -> {
            throw new AssertionError("SSE rate limit should return 429");
        });
        assertThat(sseRes.getStatus()).isEqualTo(429);
        assertThat(sseRes.getHeader("Retry-After")).isEqualTo("12");
    }

    private static <T> ObjectProvider<T> providerOf(T instance) {
        return new ObjectProvider<>() {
            @Override public T getObject(Object... args) { return instance; }
            @Override public T getIfAvailable() { return instance; }
            @Override public T getIfUnique() { return instance; }
            @Override public T getObject() { return instance; }
        };
    }
}
