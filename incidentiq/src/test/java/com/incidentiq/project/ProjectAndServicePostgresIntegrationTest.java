package com.incidentiq.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.PostgresTestcontainersConfiguration;
import com.incidentiq.audit.infrastructure.persistence.repository.SpringDataResourceAuditLogRepository;
import com.incidentiq.auth.infrastructure.persistence.repository.SpringDataRefreshTokenRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectMemberRepository;
import com.incidentiq.project.infrastructure.persistence.repository.SpringDataProjectRepository;
import com.incidentiq.service.application.port.in.VerifyServiceCredentialUseCase;
import com.incidentiq.service.application.result.VerifiedServiceCredential;
import com.incidentiq.service.domain.exception.InvalidServiceCredentialException;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.infrastructure.persistence.entity.ServiceCredentialEntity;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataMonitoredServiceRepository;
import com.incidentiq.service.infrastructure.persistence.repository.SpringDataServiceCredentialRepository;
import com.incidentiq.user.infrastructure.persistence.repository.SpringDataUserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestcontainersConfiguration.class)
class ProjectAndServicePostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpringDataServiceCredentialRepository credentialRepository;
    @Autowired private SpringDataMonitoredServiceRepository serviceRepository;
    @Autowired private SpringDataProjectMemberRepository memberRepository;
    @Autowired private SpringDataProjectRepository projectRepository;
    @Autowired private SpringDataResourceAuditLogRepository resourceAuditRepository;
    @Autowired private SpringDataRefreshTokenRepository refreshTokenRepository;
    @Autowired private SpringDataUserRepository userRepository;
    @Autowired private VerifyServiceCredentialUseCase verifyServiceCredentialUseCase;

    @BeforeEach
    void cleanDatabase() {
        credentialRepository.deleteAll();
        serviceRepository.deleteAll();
        memberRepository.deleteAll();
        projectRepository.deleteAll();
        resourceAuditRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullProjectMembershipRbacServiceLifecycleCredentialVerificationAndAuditFlow() throws Exception {
        UserSession owner = registerAndLogin("John", "Owner", "owner@example.com");
        UserSession maintainer = registerAndLogin("Mary", "Maintainer", "maintainer@example.com");
        UserSession responder = registerAndLogin("Rob", "Responder", "responder@example.com");
        UserSession viewer = registerAndLogin("Vera", "Viewer", "viewer@example.com");
        UserSession outsider = registerAndLogin("Eve", "Outsider", "outsider@example.com");

        // Owner creates project -> automatically OWNER
        MvcResult createProject = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "E-Commerce Platform",
                                  "description": "Core microservices"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("e-commerce-platform"))
                .andExpect(jsonPath("$.currentUserRole").value("OWNER"))
                .andReturn();
        String projectId = objectMapper.readTree(createProject.getResponse().getContentAsString()).get("id").asText();

        // Outsider does not see project in listing and receives 404 on direct ID access (concealed IDOR)
        mockMvc.perform(get("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.jwt()))
                .andExpect(status().isNotFound());

        // Owner adds maintainer, responder, viewer
        addMember(owner.jwt(), projectId, "maintainer@example.com", "MAINTAINER");
        addMember(owner.jwt(), projectId, "responder@example.com", "RESPONDER");
        addMember(owner.jwt(), projectId, "viewer@example.com", "VIEWER");

        // RBAC enforcement checks
        mockMvc.perform(patch("/api/v1/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hacked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responder.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Order Service\",\"environment\":\"PRODUCTION\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/transfer-ownership")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newOwnerUserId\":\"" + maintainer.userId() + "\"}"))
                .andExpect(status().isForbidden());

        // Maintainer registers Order Service in PRODUCTION and STAGING
        MvcResult prodService = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Order Service",
                                  "description": "Order processing",
                                  "environment": "PRODUCTION",
                                  "technologyStack": "Java 21, Spring Boot",
                                  "serviceVersion": "1.0.0"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String prodServiceId = objectMapper.readTree(prodService.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Order Service\",\"environment\":\"STAGING\"}"))
                .andExpect(status().isCreated());

        // Duplicate service in same project + environment returns 409
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Order Service\",\"environment\":\"PRODUCTION\"}"))
                .andExpect(status().isConflict());

        // Generate credential -> full secret returned once, DB stores hash only, list returns maskedKey
        MvcResult credRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + prodServiceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Prod Key\",\"expiresInDays\":90}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode credJson = objectMapper.readTree(credRes.getResponse().getContentAsString());
        String credId = credJson.get("credentialId").asText();
        String apiKey = credJson.get("apiKey").asText();

        ServiceCredentialEntity storedCred = credentialRepository.findById(UUID.fromString(credId)).orElseThrow();
        assertThat(storedCred.getSecretHash()).doesNotContain(apiKey);

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/services/" + prodServiceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].maskedKey").value(MatchersMasked.maskedPrefix()))
                .andExpect(jsonPath("$[0].apiKey").doesNotExist())
                .andExpect(jsonPath("$[0].secretHash").doesNotExist());

        // Verify credential port works for active service/project
        VerifiedServiceCredential verified = verifyServiceCredentialUseCase.verify(apiKey);
        assertThat(verified.serviceId()).isEqualTo(UUID.fromString(prodServiceId));
        assertThat(verified.environment()).isEqualTo(ServiceEnvironment.PRODUCTION);

        // Disable service -> credential verification rejected
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + prodServiceId + "/disable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));
        assertThatThrownBy(() -> verifyServiceCredentialUseCase.verify(apiKey))
                .isInstanceOf(InvalidServiceCredentialException.class);

        // Re-enable service, then archive project -> blocks new service and rejects credential verification
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + prodServiceId + "/enable")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + maintainer.jwt()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"));

        assertThatThrownBy(() -> verifyServiceCredentialUseCase.verify(apiKey))
                .isInstanceOf(InvalidServiceCredentialException.class);
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Blocked Service\",\"environment\":\"PRODUCTION\"}"))
                .andExpect(status().isConflict());

        // Restore project & inspect audit logs
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/restore")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.jwt()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/projects/" + projectId + "/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test
    void concurrentLastOwnerRemovalAndConcurrentCredentialRotationPreserveInvariants() throws Exception {
        UserSession owner1 = registerAndLogin("One", "Owner", "owner1@example.com");
        UserSession owner2 = registerAndLogin("Two", "Owner", "owner2@example.com");

        MvcResult created = mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner1.jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Concurrency Lab\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String projectId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        addMember(owner1.jwt(), projectId, "owner2@example.com", "OWNER");

        // Concurrent attempts to remove both owners: only ONE can succeed; the second hits 409 LastProjectOwnerException
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> removeStatuses = new ArrayList<>();
        UUID[] targets = {owner1.userId(), owner2.userId()};

        for (UUID target : targets) {
            removeStatuses.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return mockMvc.perform(delete("/api/v1/projects/" + projectId + "/members/" + target)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner1.jwt()))
                        .andReturn().getResponse().getStatus();
            }));
        }
        ready.await();
        go.countDown();

        List<Integer> removeCodes = new ArrayList<>();
        for (Future<Integer> f : removeStatuses) {
            removeCodes.add(f.get());
        }
        assertThat(removeCodes).containsExactlyInAnyOrder(204, 409);

        // Concurrent credential rotation: only ONE succeeds (200), the duplicate fails (409)
        String activeOwnerJwt = removeCodes.get(0) == 204 ? owner2.jwt() : owner1.jwt();
        MvcResult svcRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + activeOwnerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Billing Service\",\"environment\":\"PRODUCTION\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult credRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + activeOwnerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Key 1\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String credId = objectMapper.readTree(credRes.getResponse().getContentAsString()).get("credentialId").asText();

        CountDownLatch rotReady = new CountDownLatch(2);
        CountDownLatch rotGo = new CountDownLatch(1);
        List<Future<Integer>> rotStatuses = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            rotStatuses.add(pool.submit(() -> {
                rotReady.countDown();
                rotGo.await();
                return mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials/" + credId + "/rotate")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + activeOwnerJwt))
                        .andReturn().getResponse().getStatus();
            }));
        }
        rotReady.await();
        rotGo.countDown();

        List<Integer> rotCodes = new ArrayList<>();
        for (Future<Integer> f : rotStatuses) {
            rotCodes.add(f.get());
        }
        pool.shutdown();

        assertThat(rotCodes).containsExactlyInAnyOrder(200, 409);
    }

    private void addMember(String ownerJwt, String projectId, String email, String role) throws Exception {
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated());
    }

    private UserSession registerAndLogin(String first, String last, String email) throws Exception {
        MvcResult reg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "%s",
                                  "lastName": "%s",
                                  "email": "%s",
                                  "password": "very strong test passphrase"
                                }
                                """.formatted(first, last, email)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID userId = UUID.fromString(objectMapper.readTree(reg.getResponse().getContentAsString()).get("id").asText());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "very strong test passphrase"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        String jwt = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        return new UserSession(userId, jwt);
    }

    private record UserSession(UUID userId, String jwt) {
    }

    private static final class MatchersMasked {
        static org.hamcrest.Matcher<String> maskedPrefix() {
            return org.hamcrest.Matchers.allOf(
                    org.hamcrest.Matchers.startsWith("iiq_prod_"),
                    org.hamcrest.Matchers.endsWith("****")
            );
        }
    }
}
