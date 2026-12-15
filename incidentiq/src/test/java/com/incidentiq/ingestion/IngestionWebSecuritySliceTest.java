package com.incidentiq.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.ingestion.application.port.in.GetLogUseCase;
import com.incidentiq.ingestion.application.port.in.IngestBatchLogsUseCase;
import com.incidentiq.ingestion.application.port.in.IngestLogUseCase;
import com.incidentiq.ingestion.application.port.in.SearchLogsUseCase;
import com.incidentiq.ingestion.application.result.CursorPageResult;
import com.incidentiq.ingestion.application.result.IngestBatchLogsResult;
import com.incidentiq.ingestion.application.result.IngestLogResult;
import com.incidentiq.ingestion.application.result.LogDetailResult;
import com.incidentiq.ingestion.application.result.LogSummaryResult;
import com.incidentiq.ingestion.domain.exception.IngestionRateLimitExceededException;
import com.incidentiq.ingestion.domain.exception.LogEventConflictException;
import com.incidentiq.ingestion.domain.exception.LogNotFoundException;
import com.incidentiq.ingestion.domain.model.LogLevel;
import com.incidentiq.ingestion.infrastructure.config.IngestionProperties;
import com.incidentiq.ingestion.infrastructure.web.controller.LogIngestionController;
import com.incidentiq.ingestion.infrastructure.web.controller.LogQueryController;
import com.incidentiq.ingestion.infrastructure.web.filter.IngestionPayloadSizeFilter;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.security.ratelimit.ServiceCredentialAttemptLimiter;
import com.incidentiq.service.application.port.in.VerifyServiceCredentialUseCase;
import com.incidentiq.service.application.result.VerifiedServiceCredential;
import com.incidentiq.service.domain.exception.InvalidServiceCredentialException;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {LogIngestionController.class, LogQueryController.class})
@Import({
        SecurityConfig.class,
        JwtConfig.class,
        JwtRoleConverter.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        ClockConfig.class,
        CorrelationIdFilter.class,
        ServiceCredentialAttemptLimiter.class,
        IngestionProperties.class,
        IngestionPayloadSizeFilter.class,
        IngestionWebSecuritySliceTest.MetricsTestConfig.class
})
@TestPropertySource(properties = "incidentiq.ingestion.max-payload-bytes=1024")
@ActiveProfiles("test")
class IngestionWebSecuritySliceTest {

    @TestConfiguration
    static class MetricsTestConfig {
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    private static final String API_KEY = "iiq_prod_abcd1234ef56.secretvalue0123456789abcdef";
    private static final UUID PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SERVICE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID CREDENTIAL_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID USER_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;
    @Autowired private MeterRegistry meterRegistry;

    @MockitoBean private VerifyServiceCredentialUseCase verifyServiceCredentialUseCase;
    @MockitoBean private IngestLogUseCase ingestLogUseCase;
    @MockitoBean private IngestBatchLogsUseCase ingestBatchLogsUseCase;
    @MockitoBean private SearchLogsUseCase searchLogsUseCase;
    @MockitoBean private GetLogUseCase getLogUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void rejectsMissingAndInvalidApiKeyAndTracksAuthFailuresMetric() throws Exception {
        double before = meterRegistry.get("incidentiq.ingestion.authentication.failures").counter().count();

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        when(verifyServiceCredentialUseCase.verify("bad-key"))
                .thenThrow(new InvalidServiceCredentialException("Invalid service API key"));

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", "bad-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        double after = meterRegistry.get("incidentiq.ingestion.authentication.failures").counter().count();
        assertThat(after - before).isEqualTo(2.0);
        verifyNoInteractions(ingestLogUseCase);
    }

    @Test
    void enforcesStrictIsolationBetweenHumanJwtAndServiceApiKeyChains() throws Exception {
        String humanJwt = issueJwt(USER_ID, "USER");

        // Human JWT must NOT authenticate ingestion endpoints
        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + humanJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"e-1\",\"level\":\"ERROR\",\"message\":\"fail\",\"occurredAt\":\"2026-12-01T12:00:00Z\"}"))
                .andExpect(status().isUnauthorized());

        // Service API key must NOT authenticate human query endpoints
        mockMvc.perform(get("/api/v1/projects/{projectId}/logs", PROJECT_ID)
                        .header("X-IncidentIQ-API-Key", API_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ingestsSingleBatchConflictAndRateLimitWithProperStatusCodes() throws Exception {
        when(verifyServiceCredentialUseCase.verify(API_KEY))
                .thenReturn(new VerifiedServiceCredential(CREDENTIAL_ID, SERVICE_ID, PROJECT_ID, ServiceEnvironment.PRODUCTION));

        UUID logId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-01T12:00:05Z");
        when(ingestLogUseCase.ingest(any()))
                .thenReturn(new IngestLogResult("evt-1", logId, IngestLogResult.Status.INGESTED, now))
                .thenReturn(new IngestLogResult("evt-1", logId, IngestLogResult.Status.DUPLICATE, now))
                .thenThrow(new LogEventConflictException("Conflicting content for eventId"))
                .thenThrow(new IngestionRateLimitExceededException("Rate limit exceeded", 15L));

        String singleBody = """
                {
                  "eventId": "evt-1",
                  "level": "ERROR",
                  "message": "Database pool exhausted",
                  "occurredAt": "2026-12-01T12:00:00Z"
                }
                """;

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("INGESTED"))
                .andExpect(jsonPath("$.logId").value(logId.toString()));

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleBody))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "15"))
                .andExpect(jsonPath("$.status").value(429));

        when(ingestBatchLogsUseCase.ingestBatch(any()))
                .thenReturn(new IngestBatchLogsResult("b-1", 2, 1, 0, 1,
                        List.of(new IngestBatchLogsResult.BatchItemError(1, "bad", "INVALID_LOG_LEVEL", "Bad level"))));

        mockMvc.perform(post("/api/v1/logs/ingest/batch")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchId\":\"b-1\",\"logs\":[{\"eventId\":\"e1\",\"level\":\"ERROR\",\"message\":\"ok\",\"occurredAt\":\"2026-12-01T12:00:00Z\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inserted").value(1))
                .andExpect(jsonPath("$.rejected").value(1));
    }

    @Test
    void rejectsOversizedIngestionPayloadBeforeJacksonDeserialization() throws Exception {
        String largeMessage = "x".repeat(1500);
        String payload = "{\"eventId\":\"big\",\"level\":\"INFO\",\"message\":\"" + largeMessage + "\",\"occurredAt\":\"2026-12-01T12:00:00Z\"}";

        mockMvc.perform(post("/api/v1/logs/ingest")
                        .header("X-IncidentIQ-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.status").value(413));

        verifyNoInteractions(ingestLogUseCase);
    }

    @Test
    void queriesLogsWithJwtAndMapsAuthorizationAndNotFoundErrors() throws Exception {
        String jwt = issueJwt(USER_ID, "USER");
        UUID logId = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-01T12:00:00Z");

        when(searchLogsUseCase.search(any())).thenReturn(new CursorPageResult<>(
                List.of(new LogSummaryResult(
                        logId, "evt-1", SERVICE_ID, "orders-api", "PROD", LogLevel.ERROR,
                        "Timeout", null, null, null, now, now
                )),
                "cursor-next",
                true
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/logs", PROJECT_ID)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].serviceName").value("orders-api"))
                .andExpect(jsonPath("$.hasMore").value(true));

        when(getLogUseCase.getLog(PROJECT_ID, logId, USER_ID))
                .thenReturn(new LogDetailResult(
                        logId, "evt-1", PROJECT_ID, SERVICE_ID, "orders-api", "PROD", LogLevel.ERROR,
                        "Timeout", null, null, null, null, null, null, null, Map.of(), "1.0.0", now, now
                ))
                .thenThrow(new ProjectAccessDeniedException("Forbidden"))
                .thenThrow(new LogNotFoundException("Not found"));

        mockMvc.perform(get("/api/v1/projects/{projectId}/logs/{logId}", PROJECT_ID, logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value("evt-1"));

        mockMvc.perform(get("/api/v1/projects/{projectId}/logs/{logId}", PROJECT_ID, logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/projects/{projectId}/logs/{logId}", PROJECT_ID, logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isNotFound());

        verify(searchLogsUseCase).search(any());
        verify(getLogUseCase, org.mockito.Mockito.times(3)).getLog(eq(PROJECT_ID), eq(logId), eq(USER_ID));
    }

    @Test
    void allowsCorsPreflightForAllowedOriginWithServiceApiKeyHeaderAndRejectsUntrustedOrigin() throws Exception {
        mockMvc.perform(options("/api/v1/logs/ingest")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type, X-Correlation-Id, X-IncidentIQ-API-Key"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, org.hamcrest.Matchers.containsString("X-IncidentIQ-API-Key")));

        mockMvc.perform(options("/api/v1/logs/ingest")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-IncidentIQ-API-Key"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ingestLogUseCase);
    }

    private String issueJwt(UUID userId, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .subject(userId.toString())
                .audience(List.of("incidentiq-api"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .id(UUID.randomUUID().toString())
                .claim("roles", List.of(role))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }
}
