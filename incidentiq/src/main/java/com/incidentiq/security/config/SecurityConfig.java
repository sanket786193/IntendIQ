package com.incidentiq.security.config;

import com.incidentiq.reliability.infrastructure.ratelimit.ApiRateLimitAndBackpressureFilter;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.filter.ServiceApiKeyAuthenticationFilter;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.security.ratelimit.ServiceCredentialAttemptLimiter;
import com.incidentiq.service.application.port.in.VerifyServiceCredentialUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

/**
 * Configures two strictly isolated stateless security filter chains:
 * <ol>
 *   <li>{@code @Order(1)}: Machine-to-machine {@code X-IncidentIQ-API-Key} chain scoped strictly to {@code /api/v1/logs/ingest/**}.</li>
 *   <li>{@code @Order(2)}: Human RS256 Bearer JWT OAuth2 Resource Server chain for management and query APIs.</li>
 * </ol>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain ingestionSecurityFilterChain(
            HttpSecurity http,
            CorsConfigurationSource corsConfigurationSource,
            ObjectProvider<VerifyServiceCredentialUseCase> verifyCredentialUseCaseProvider,
            ObjectProvider<ServiceCredentialAttemptLimiter> attemptLimiterProvider,
            CustomAuthenticationEntryPoint authenticationEntryPoint,
            CustomAccessDeniedHandler accessDeniedHandler,
            ObjectMapper objectMapper,
            ObjectProvider<MeterRegistry> meterRegistryProvider
    ) throws Exception {
        VerifyServiceCredentialUseCase verifyUseCase = verifyCredentialUseCaseProvider.getIfAvailable();
        ServiceCredentialAttemptLimiter attemptLimiter = attemptLimiterProvider.getIfAvailable();
        MeterRegistry meterRegistry = meterRegistryProvider.getIfAvailable(SimpleMeterRegistry::new);

        http
                .securityMatcher("/api/v1/logs/ingest/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .cacheControl(Customizer.withDefaults())
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/api/v1/logs/ingest/**").permitAll()
                        .anyRequest().hasRole("INGESTION_SERVICE")
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                );

        if (verifyUseCase != null && attemptLimiter != null) {
            ServiceApiKeyAuthenticationFilter apiKeyFilter = new ServiceApiKeyAuthenticationFilter(
                    verifyUseCase,
                    attemptLimiter,
                    authenticationEntryPoint,
                    objectMapper,
                    meterRegistry
            );
            http.addFilterBefore(apiKeyFilter, UsernamePasswordAuthenticationFilter.class);
        }

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            CustomAuthenticationEntryPoint authenticationEntryPoint,
            CustomAccessDeniedHandler accessDeniedHandler,
            CorsConfigurationSource corsConfigurationSource,
            ObjectProvider<ApiRateLimitAndBackpressureFilter> apiRateLimitFilterProvider,
            @Value("${incidentiq.observability.metrics-allow-unauthenticated:false}") boolean allowUnauthMetrics,
            @Value("${springdoc.api-docs.enabled:false}") boolean openApiDocsEnabled,
            @Value("${incidentiq.demo.enabled:false}") boolean demoEnabled
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .referrerPolicy(rp -> rp.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .cacheControl(Customizer.withDefaults())
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                openApiDocsEnabled
                                        ? "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'none'"
                                        : "default-src 'none'; frame-ancestors 'none'"
                        ))
                )
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.POST,
                                    "/api/v1/auth/register",
                                    "/api/v1/auth/login",
                                    "/api/v1/auth/refresh",
                                    "/api/v1/auth/logout"
                            ).permitAll()
                            .requestMatchers(HttpMethod.GET,
                                    "/actuator/health",
                                    "/actuator/health/liveness",
                                    "/actuator/health/readiness"
                            ).permitAll();
                    if (openApiDocsEnabled) {
                        auth.requestMatchers(HttpMethod.GET,
                                        "/v3/api-docs",
                                        "/v3/api-docs/**",
                                        "/swagger-ui/**",
                                        "/swagger-ui.html"
                                ).permitAll();
                    }
                    if (allowUnauthMetrics) {
                        auth.requestMatchers(HttpMethod.GET, "/actuator/prometheus", "/actuator/metrics", "/actuator/metrics/**")
                                .permitAll();
                    } else {
                        auth.requestMatchers(HttpMethod.GET, "/actuator/prometheus", "/actuator/metrics", "/actuator/metrics/**")
                                .hasRole("ADMIN");
                    }
                    if (demoEnabled) {
                        auth.requestMatchers("/api/v1/demo/**").permitAll();
                    }
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
                            .requestMatchers("/api/v1/users/me/notification-preferences/**").authenticated()
                            .requestMatchers("/api/v1/notifications/**").authenticated()
                            .requestMatchers(HttpMethod.POST, "/api/v1/auth/change-password").authenticated()
                            .requestMatchers("/api/v1/projects/**").authenticated()
                            .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                            .anyRequest().denyAll();
                })
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder)
                                .jwtAuthenticationConverter(jwtAuthenticationConverter)
                        )
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                );

        ApiRateLimitAndBackpressureFilter apiRateLimitFilter = apiRateLimitFilterProvider.getIfAvailable();
        if (apiRateLimitFilter != null) {
            http.addFilterAfter(apiRateLimitFilter, BearerTokenAuthenticationFilter.class);
        }

        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter(JwtRoleConverter roleConverter) {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roleConverter);
        return converter;
    }

    @Bean
    public PasswordEncoder passwordEncoder(SecurityProperties properties) {
        SecurityProperties.Password pw = properties.getPassword();
        Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(
                pw.getSaltLength(),
                pw.getHashLength(),
                pw.getParallelism(),
                pw.getMemoryKb(),
                pw.getIterations()
        );
        Map<String, PasswordEncoder> encoders = new HashMap<>();
        encoders.put("argon2", argon2);
        encoders.put("bcrypt", new BCryptPasswordEncoder(12));
        return new DelegatingPasswordEncoder("argon2", encoders);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getCors().getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "X-Correlation-Id",
                "Last-Event-ID",
                "Idempotency-Key",
                "X-IncidentIQ-API-Key",
                "X-IncidentIQ-Demo-Token"
        ));
        configuration.setExposedHeaders(List.of(
                "X-Correlation-Id", "Retry-After", "X-RateLimit-Remaining", "X-Backpressure-Level"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
