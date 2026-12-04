package com.incidentiq.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.auth.application.port.in.ChangePasswordUseCase;
import com.incidentiq.auth.application.port.in.LoginUseCase;
import com.incidentiq.auth.application.port.in.LogoutUseCase;
import com.incidentiq.auth.application.port.in.RefreshTokenUseCase;
import com.incidentiq.auth.application.port.in.RegisterUserUseCase;
import com.incidentiq.auth.application.result.AuthTokensResult;
import com.incidentiq.auth.application.result.RegisteredUserResult;
import com.incidentiq.auth.infrastructure.web.controller.AuthController;
import com.incidentiq.common.exception.RateLimitExceededException;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.user.application.port.in.GetCurrentUserUseCase;
import com.incidentiq.user.application.port.in.ListUsersUseCase;
import com.incidentiq.user.application.result.UserProfileResult;
import com.incidentiq.user.application.result.UserSummaryResult;
import com.incidentiq.user.domain.model.UserStatus;
import com.incidentiq.user.infrastructure.web.controller.AdminUserController;
import com.incidentiq.user.infrastructure.web.controller.UserProfileController;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {AuthController.class, UserProfileController.class, AdminUserController.class})
@Import({
        SecurityConfig.class,
        JwtConfig.class,
        JwtRoleConverter.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        ClockConfig.class,
        CorrelationIdFilter.class
})
@ActiveProfiles("test")
class WebSecuritySliceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private RegisterUserUseCase registerUserUseCase;
    @MockitoBean
    private LoginUseCase loginUseCase;
    @MockitoBean
    private RefreshTokenUseCase refreshTokenUseCase;
    @MockitoBean
    private LogoutUseCase logoutUseCase;
    @MockitoBean
    private ChangePasswordUseCase changePasswordUseCase;
    @MockitoBean
    private GetCurrentUserUseCase getCurrentUserUseCase;
    @MockitoBean
    private ListUsersUseCase listUsersUseCase;
    @MockitoBean
    private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void registrationIgnoresPrivilegeEscalationPayloadAndReturnsCreated() throws Exception {
        UUID userId = UUID.randomUUID();
        when(registerUserUseCase.register(any())).thenReturn(new RegisteredUserResult(
                userId, "Alice", "Smith", "alice@example.com",
                UserStatus.ACTIVE, Set.of("USER"), Instant.now()
        ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Alice",
                                  "lastName": "Smith",
                                  "email": "alice@example.com",
                                  "password": "correct horse battery staple",
                                  "roles": ["ADMIN"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void loginSetsNoStoreCacheHeaders() throws Exception {
        when(loginUseCase.login(any())).thenReturn(new AuthTokensResult(
                "jwt-token", "opaque-refresh", "Bearer", 900L
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice@example.com",
                                  "password": "correct horse battery staple"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
    }

    @Test
    void protectedEndpointsRejectUnauthenticatedAndInvalidTokensWithProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        String expired = mintJwt(UUID.randomUUID(), List.of("USER"), "incidentiq", "incidentiq-api",
                Instant.now().minusSeconds(600), Instant.now().minusSeconds(60));
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String wrongIssuer = mintJwt(UUID.randomUUID(), List.of("USER"), "other-issuer", "incidentiq-api",
                Instant.now(), Instant.now().plusSeconds(300));
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongIssuer))
                .andExpect(status().isUnauthorized());

        String wrongAudience = mintJwt(UUID.randomUUID(), List.of("USER"), "incidentiq", "wrong-aud",
                Instant.now(), Instant.now().plusSeconds(300));
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongAudience))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rbacBlocksUserFromAdminEndpointAndAllowsAdmin() throws Exception {
        UUID userId = UUID.randomUUID();
        String userJwt = mintJwt(userId, List.of("USER"), "incidentiq", "incidentiq-api",
                Instant.now(), Instant.now().plusSeconds(300));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());

        verify(recordAuthAuditUseCase).record(
                eq(userId),
                eq(AuthAuditEventType.ACCESS_DENIED),
                eq(AuditOutcome.DENIED),
                any(),
                any()
        );

        UUID adminId = UUID.randomUUID();
        String adminJwt = mintJwt(adminId, List.of("ADMIN"), "incidentiq", "incidentiq-api",
                Instant.now(), Instant.now().plusSeconds(300));
        when(listUsersUseCase.listUsers(0, 20)).thenReturn(new PagedResponse<>(
                List.of(new UserSummaryResult(userId, "Alice", "Smith", "alice@example.com",
                        UserStatus.ACTIVE, Set.of("USER"), Instant.now())),
                0, 20, 1, 1, true, true
        ));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("alice@example.com"))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
    }

    @Test
    void authenticatedUserCanFetchProfileAndUnspecifiedRoutesDenyByDefault() throws Exception {
        UUID userId = UUID.randomUUID();
        String userJwt = mintJwt(userId, List.of("USER"), "incidentiq", "incidentiq-api",
                Instant.now(), Instant.now().plusSeconds(300));
        when(getCurrentUserUseCase.getCurrentUser(any())).thenReturn(new UserProfileResult(
                userId, "Alice", "Smith", "alice@example.com",
                UserStatus.ACTIVE, Set.of("USER"), Instant.now(), Instant.now()
        ));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));

        mockMvc.perform(get("/api/v1/unspecified-endpoint")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void rateLimitReturns429WithRetryAfterHeader() throws Exception {
        when(loginUseCase.login(any()))
                .thenThrow(new RateLimitExceededException("Too many login attempts; please retry later", 120));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice@example.com",
                                  "password": "correct horse battery staple"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "120"))
                .andExpect(jsonPath("$.status").value(429));
    }

    private String mintJwt(
            UUID subject,
            List<String> roles,
            String issuer,
            String audience,
            Instant issuedAt,
            Instant expiresAt
    ) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject.toString())
                .audience(List.of(audience))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("roles", roles)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                claims
        )).getTokenValue();
    }
}
