package com.incidentiq.security.filter;

import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.common.response.ProblemDetailFactory;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.security.principal.ServicePrincipal;
import com.incidentiq.security.ratelimit.ServiceCredentialAttemptLimiter;
import com.incidentiq.service.application.port.in.VerifyServiceCredentialUseCase;
import com.incidentiq.service.application.result.VerifiedServiceCredential;
import com.incidentiq.service.domain.exception.InvalidServiceCredentialException;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Machine-to-machine authentication filter for {@code /api/v1/logs/ingest/**}.
 * Authenticates solely via {@code X-IncidentIQ-API-Key} and never accepts human JWTs.
 *
 * <p>Intentionally not annotated with {@code @Component} so Spring Boot does not auto-register
 * it on non-ingestion filter chains.
 */
public class ServiceApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-IncidentIQ-API-Key";

    private final VerifyServiceCredentialUseCase verifyCredentialUseCase;
    private final ServiceCredentialAttemptLimiter attemptLimiter;
    private final CustomAuthenticationEntryPoint authenticationEntryPoint;
    private final ObjectMapper objectMapper;
    private final Counter authFailuresCounter;

    public ServiceApiKeyAuthenticationFilter(
            VerifyServiceCredentialUseCase verifyCredentialUseCase,
            ServiceCredentialAttemptLimiter attemptLimiter,
            CustomAuthenticationEntryPoint authenticationEntryPoint,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry
    ) {
        this.verifyCredentialUseCase = verifyCredentialUseCase;
        this.attemptLimiter = attemptLimiter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.objectMapper = objectMapper;
        this.authFailuresCounter = Counter.builder("incidentiq.ingestion.authentication.failures")
                .description("Total failed service API key authentication attempts")
                .register(meterRegistry);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String apiKey = request.getHeader(API_KEY_HEADER);
        if (apiKey == null || apiKey.isBlank()) {
            authFailuresCounter.increment();
            authenticationEntryPoint.commence(
                    request,
                    response,
                    new BadCredentialsException("Missing service API key")
            );
            return;
        }

        String clientIp = request.getRemoteAddr();
        try {
            attemptLimiter.checkAllowed(clientIp);
        } catch (RateLimitExceededException ex) {
            authFailuresCounter.increment();
            ProblemDetail problem = ProblemDetailFactory.create(
                    HttpStatus.TOO_MANY_REQUESTS,
                    ex.getMessage(),
                    request.getRequestURI()
            );
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), problem);
            return;
        }

        try {
            VerifiedServiceCredential verified = verifyCredentialUseCase.verify(apiKey);
            attemptLimiter.reset(clientIp);
            ServicePrincipal principal = new ServicePrincipal(
                    verified.serviceId(),
                    verified.projectId(),
                    verified.environment().name(),
                    verified.credentialId()
            );
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_INGESTION_SERVICE"))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
            filterChain.doFilter(request, response);
        } catch (InvalidServiceCredentialException ex) {
            SecurityContextHolder.clearContext();
            attemptLimiter.recordFailure(clientIp);
            authFailuresCounter.increment();
            authenticationEntryPoint.commence(
                    request,
                    response,
                    new BadCredentialsException("Invalid or inactive service credential")
            );
        }
    }
}
