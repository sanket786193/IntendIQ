package com.incidentiq.reliability.infrastructure.ratelimit;

import com.incidentiq.reliability.application.port.BackpressurePort;
import com.incidentiq.reliability.application.port.BackpressurePort.WorkClass;
import com.incidentiq.reliability.application.port.DistributedRateLimiterPort;
import com.incidentiq.reliability.application.port.TrustedClientIpPort;
import com.incidentiq.reliability.domain.RateLimitCategory;
import com.incidentiq.reliability.domain.RateLimitDecision;
import com.incidentiq.reliability.domain.TokenBucketPolicy;
import com.incidentiq.reliability.infrastructure.config.ReliabilityProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Enforces distributed API rate limits (management, AI investigations, knowledge uploads,
 * rule simulations, integration tests, SSE connections) and adaptive backpressure shedding.
 */
@Component
public class ApiRateLimitAndBackpressureFilter extends OncePerRequestFilter {

    private final ObjectProvider<DistributedRateLimiterPort> rateLimiterProvider;
    private final ObjectProvider<BackpressurePort> backpressureProvider;
    private final ObjectProvider<TrustedClientIpPort> clientIpResolverProvider;
    private final ObjectProvider<ReliabilityProperties> propertiesProvider;
    private final ObjectProvider<ObjectMapper> objectMapperProvider;

    public ApiRateLimitAndBackpressureFilter(
            ObjectProvider<DistributedRateLimiterPort> rateLimiterProvider,
            ObjectProvider<BackpressurePort> backpressureProvider,
            ObjectProvider<TrustedClientIpPort> clientIpResolverProvider,
            ObjectProvider<ReliabilityProperties> propertiesProvider,
            ObjectProvider<ObjectMapper> objectMapperProvider
    ) {
        this.rateLimiterProvider = rateLimiterProvider;
        this.backpressureProvider = backpressureProvider;
        this.clientIpResolverProvider = clientIpResolverProvider;
        this.propertiesProvider = propertiesProvider;
        this.objectMapperProvider = objectMapperProvider;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null
                || !uri.startsWith("/api/v1/")
                || uri.startsWith("/api/v1/auth/")
                || uri.startsWith("/api/v1/logs")
                || uri.startsWith("/api/v1/demo");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        RouteClassification route = classify(request.getMethod(), request.getRequestURI());

        BackpressurePort backpressure = backpressureProvider.getIfAvailable();
        if (backpressure != null) {
            BackpressurePort.Decision bpDecision = backpressure.evaluateAndAdmit(route.workClass());
            response.setHeader("X-Backpressure-Level", bpDecision.level().name());
            if (!bpDecision.admitted()) {
                writeProblem(
                        request,
                        response,
                        503,
                        "Service Overloaded",
                        bpDecision.reason(),
                        bpDecision.retryAfterSeconds(),
                        "SERVICE_OVERLOADED");
                return;
            }
        }

        DistributedRateLimiterPort rateLimiter = rateLimiterProvider.getIfAvailable();
        if (rateLimiter != null) {
            String subjectKey = resolvePrincipalOrIpKey(request);
            TokenBucketPolicy policy = resolvePolicy(route.category());
            RateLimitDecision rlDecision = rateLimiter.consume(route.category(), policy, subjectKey, 1L);
            response.setHeader("X-RateLimit-Remaining", String.valueOf(rlDecision.remainingTokens()));
            if (rlDecision.fallbackUsed()) {
                response.setHeader("X-RateLimit-Fallback", rlDecision.source());
            }

            if (!rlDecision.allowed()) {
                int status = "redis_unavailable_fail_closed".equals(rlDecision.source()) ? 503 : 429;
                String title = status == 503 ? "Quota Backend Temporarily Unavailable" : "Too Many Requests";
                String detail = status == 503
                        ? "Distributed quota verification is temporarily unavailable; please retry shortly."
                        : "Rate limit exceeded for " + route.category().keyPrefix() + ". Please retry later.";
                writeProblem(
                        request,
                        response,
                        status,
                        title,
                        detail,
                        rlDecision.retryAfterSeconds(),
                        status == 503 ? "QUOTA_BACKEND_UNAVAILABLE" : "RATE_LIMIT_EXCEEDED");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private RouteClassification classify(String method, String uri) {
        boolean isPost = "POST".equalsIgnoreCase(method);
        if (isPost && (uri.endsWith("/analyses") || (uri.contains("/analyses/jobs/") && uri.endsWith("/retry")))) {
            return new RouteClassification(RateLimitCategory.AI_INVESTIGATION, WorkClass.AI_INVESTIGATION);
        }
        if (isPost && (uri.endsWith("/knowledge/documents") || uri.endsWith("/knowledge/documents/upload")
                || uri.contains("/knowledge/documents/") && uri.endsWith("/reindex"))) {
            return new RouteClassification(RateLimitCategory.KNOWLEDGE_UPLOAD, WorkClass.KNOWLEDGE_UPLOAD);
        }
        if (isPost && uri.contains("/detection-rules/") && uri.endsWith("/simulate")) {
            return new RouteClassification(RateLimitCategory.RULE_SIMULATION, WorkClass.RULE_SIMULATION);
        }
        if (isPost && uri.contains("/notifications/integrations/") && uri.endsWith("/test")) {
            return new RouteClassification(RateLimitCategory.INTEGRATION_TEST, WorkClass.AI_INVESTIGATION);
        }
        if ("GET".equalsIgnoreCase(method) && uri.endsWith("/events/stream")) {
            return new RouteClassification(RateLimitCategory.SSE_CONNECTION, WorkClass.SSE_STREAM);
        }
        return new RouteClassification(RateLimitCategory.MANAGEMENT_API, WorkClass.DASHBOARD_QUERY);
    }

    private TokenBucketPolicy resolvePolicy(RateLimitCategory category) {
        ReliabilityProperties properties = propertiesProvider.getIfAvailable(ReliabilityProperties::new);
        ReliabilityProperties.RateLimit rl = properties.getRateLimit();
        return switch (category) {
            case MANAGEMENT_API -> TokenBucketPolicy.perWindow(
                    category, Math.max(1, rl.getApiManagementPerMinute()), Duration.ofMinutes(1));
            case AI_INVESTIGATION -> TokenBucketPolicy.perWindow(
                    category, Math.max(1, rl.getAiInvestigationPerHour()), Duration.ofHours(1));
            case KNOWLEDGE_UPLOAD -> TokenBucketPolicy.perWindow(
                    category, Math.max(1, rl.getKnowledgeUploadPerHour()), Duration.ofHours(1));
            case RULE_SIMULATION -> TokenBucketPolicy.perWindow(
                    category, Math.max(1, rl.getRuleSimulationPerHour()), Duration.ofHours(1));
            case INTEGRATION_TEST -> TokenBucketPolicy.perWindow(
                    category, Math.max(1, rl.getIntegrationTestPerHour()), Duration.ofHours(1));
            default -> category.defaultPolicy();
        };
    }

    private String resolvePrincipalOrIpKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof Jwt jwt && jwt.getSubject() != null) {
            return "user:" + jwt.getSubject();
        }
        TrustedClientIpPort clientIpResolver = clientIpResolverProvider.getIfAvailable();
        String ip = clientIpResolver != null
                ? clientIpResolver.resolveClientIp(
                        request.getRemoteAddr(),
                        request.getHeader("X-Forwarded-For"),
                        request.getHeader("X-Real-IP"))
                : (request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown");
        return "ip:" + ip;
    }

    private void writeProblem(
            HttpServletRequest request,
            HttpServletResponse response,
            int status,
            String title,
            String detail,
            long retryAfterSeconds,
            String errorCode
    ) throws IOException {
        response.setStatus(status);
        response.setHeader("Retry-After", String.valueOf(Math.max(1L, retryAfterSeconds)));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", URI.create("https://incidentiq.dev/errors/" + errorCode.toLowerCase()).toString());
        body.put("title", title);
        body.put("status", status);
        body.put("detail", detail);
        body.put("instance", request.getRequestURI());
        body.put("errorCode", errorCode);
        body.put("retryAfterSeconds", Math.max(1L, retryAfterSeconds));
        body.put("timestamp", Instant.now().toString());
        String correlationId = MDC.get("correlationId");
        if (correlationId != null && !correlationId.isBlank()) {
            body.put("correlationId", correlationId);
        }

        ObjectMapper mapper = objectMapperProvider.getIfAvailable();
        if (mapper != null) {
            response.getWriter().write(mapper.writeValueAsString(body));
        } else {
            response.getWriter().write("{\"status\":" + status + ",\"title\":\"" + title + "\"}");
        }
    }

    private record RouteClassification(RateLimitCategory category, WorkClass workClass) {
    }
}
