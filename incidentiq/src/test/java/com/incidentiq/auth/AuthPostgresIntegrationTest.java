package com.incidentiq.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataAuthAuditLogRepository;
import com.incidentiq.auth.application.port.out.TokenProviderPort;
import com.incidentiq.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.user.infrastructure.persistence.entity.RoleEntity;
import com.incidentiq.user.infrastructure.persistence.entity.UserEntity;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataRoleRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestcontainersConfiguration.class)
class AuthPostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private SpringDataUserRepository userRepository;
    @Autowired
    private SpringDataRoleRepository roleRepository;
    @Autowired
    private SpringDataRefreshTokenRepository refreshTokenRepository;
    @Autowired
    private SpringDataAuthAuditLogRepository auditLogRepository;
    @Autowired
    private TokenProviderPort tokenProvider;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        refreshTokenRepository.deleteAll();
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullAuthLifecycleRotationReplayDetectionPasswordChangeAndRbac() throws Exception {
        // 1. Register with privilege escalation attempt ("roles":["ADMIN"]) -> ignored, assigned USER only
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Alice",
                                  "lastName": "Ops",
                                  "email": "Alice.Ops@Example.com",
                                  "password": "correct horse battery staple",
                                  "roles": ["ADMIN"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice.ops@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // 2. Duplicate registration returns 409
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Alice",
                                  "lastName": "Ops",
                                  "email": "alice.ops@example.com",
                                  "password": "correct horse battery staple"
                                }
                                """))
                .andExpect(status().isConflict());

        // 3. Login returns signed JWT and opaque refresh token; DB stores only hash
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice.ops@example.com",
                                  "password": "correct horse battery staple"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, Matchers.containsString("no-store")))
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("accessToken").asText();
        String refreshToken1 = loginJson.get("refreshToken").asText();

        String expectedHash1 = tokenProvider.hashRefreshToken(refreshToken1);
        RefreshTokenEntity stored1 = refreshTokenRepository.findByTokenHash(expectedHash1).orElseThrow();
        assertThat(stored1.getTokenHash()).isNotEqualTo(refreshToken1);

        // 4. GET /api/v1/users/me works; GET /api/v1/admin/users denied (403)
        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice.ops@example.com"));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden());

        // 5. Refresh token rotation
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken1 + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String refreshToken2 = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refreshToken").asText();
        assertThat(refreshToken2).isNotEqualTo(refreshToken1);

        // 6. Replaying consumed refreshToken1 must return 401 AND commit family revocation
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken1 + "\"}"))
                .andExpect(status().isUnauthorized());

        RefreshTokenEntity stored2 = refreshTokenRepository
                .findByTokenHash(tokenProvider.hashRefreshToken(refreshToken2)).orElseThrow();
        assertThat(stored2.getRevokedAt()).isNotNull();

        // 7. Subsequent use of refreshToken2 fails because the family was revoked
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken2 + "\"}"))
                .andExpect(status().isUnauthorized());

        // 8. Change password revokes all active sessions; new password works
        MvcResult relogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice.ops@example.com",
                                  "password": "correct horse battery staple"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode reloginJson = objectMapper.readTree(relogin.getResponse().getContentAsString());
        String accessToken2 = reloginJson.get("accessToken").asText();
        String refreshToken3 = reloginJson.get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "correct horse battery staple",
                                  "newPassword": "new ultra strong passphrase"
                                }
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken3 + "\"}"))
                .andExpect(status().isUnauthorized());

        // 9. Audit logs captured even across failed/rejected flows
        assertThat(auditLogRepository.findAll()).isNotEmpty();
    }

    @Test
    void concurrentRefreshRequestsAllowOnlySingleSuccessorAndRevokeFamily() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Bob",
                                  "lastName": "Race",
                                  "email": "bob.race@example.com",
                                  "password": "concurrent safe passphrase"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bob.race@example.com",
                                  "password": "concurrent safe passphrase"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String refreshToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .get("refreshToken").asText();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> statuses = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            statuses.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return mockMvc.perform(post("/api/v1/auth/refresh")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        ready.await();
        go.countDown();

        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : statuses) {
            codes.add(f.get());
        }
        pool.shutdown();

        assertThat(codes).containsExactlyInAnyOrder(200, 401);
    }

    @Test
    void adminEndpointAccessibleOnlyToAdminAndSqlInjectionInputSafelyHandled() throws Exception {
        RoleEntity adminRole = roleRepository.findByName("ADMIN").orElseThrow();
        Instant now = Instant.now();
        UserEntity adminEntity = new UserEntity(
                UUID.randomUUID(),
                "Root",
                "Admin",
                "admin@example.com",
                passwordEncoder.encode("admin super passphrase"),
                com.incidentiq.user.domain.model.UserStatus.ACTIVE,
                null,
                now,
                now
        );
        adminEntity.addRole(adminRole, now);
        userRepository.saveAndFlush(adminEntity);

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin@example.com",
                                  "password": "admin super passphrase"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String adminJwt = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("accessToken").asText();

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("admin@example.com"))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());

        // SQL injection string in email does not trigger 500 or leak SQL error
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin@example.com' OR '1'='1",
                                  "password": "anything-long-enough"
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }
}
