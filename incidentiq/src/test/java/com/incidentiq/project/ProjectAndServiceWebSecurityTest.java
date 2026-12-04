package com.incidentiq.project;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.project.application.port.in.AddProjectMemberUseCase;
import com.incidentiq.project.application.port.in.ArchiveProjectUseCase;
import com.incidentiq.project.application.port.in.CreateProjectUseCase;
import com.incidentiq.project.application.port.in.GetProjectUseCase;
import com.incidentiq.project.application.port.in.ListProjectAuditLogsUseCase;
import com.incidentiq.project.application.port.in.ListProjectMembersUseCase;
import com.incidentiq.project.application.port.in.ListProjectsUseCase;
import com.incidentiq.project.application.port.in.RemoveProjectMemberUseCase;
import com.incidentiq.project.application.port.in.RestoreProjectUseCase;
import com.incidentiq.project.application.port.in.TransferProjectOwnershipUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectMemberRoleUseCase;
import com.incidentiq.project.application.port.in.UpdateProjectUseCase;
import com.incidentiq.project.application.result.ProjectResult;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.project.domain.exception.ProjectNotFoundException;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.project.infrastructure.web.controller.ProjectController;
import com.incidentiq.project.infrastructure.web.controller.ProjectMembershipController;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import com.incidentiq.service.application.port.in.ArchiveServiceUseCase;
import com.incidentiq.service.application.port.in.DisableServiceUseCase;
import com.incidentiq.service.application.port.in.EnableServiceUseCase;
import com.incidentiq.service.application.port.in.GenerateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.GetServiceUseCase;
import com.incidentiq.service.application.port.in.ListServiceCredentialsUseCase;
import com.incidentiq.service.application.port.in.ListServicesUseCase;
import com.incidentiq.service.application.port.in.RegisterServiceUseCase;
import com.incidentiq.service.application.port.in.RevokeServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.RotateServiceCredentialUseCase;
import com.incidentiq.service.application.port.in.UpdateServiceUseCase;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;
import com.incidentiq.service.domain.model.CredentialStatus;
import com.incidentiq.service.infrastructure.web.controller.ServiceController;
import com.incidentiq.service.infrastructure.web.controller.ServiceCredentialController;
import java.time.Instant;
import java.util.List;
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

@WebMvcTest(controllers = {
        ProjectController.class,
        ProjectMembershipController.class,
        ServiceController.class,
        ServiceCredentialController.class
})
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
class ProjectAndServiceWebSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean private CreateProjectUseCase createProjectUseCase;
    @MockitoBean private GetProjectUseCase getProjectUseCase;
    @MockitoBean private ListProjectsUseCase listProjectsUseCase;
    @MockitoBean private UpdateProjectUseCase updateProjectUseCase;
    @MockitoBean private ArchiveProjectUseCase archiveProjectUseCase;
    @MockitoBean private RestoreProjectUseCase restoreProjectUseCase;
    @MockitoBean private ListProjectAuditLogsUseCase listProjectAuditLogsUseCase;
    @MockitoBean private ListProjectMembersUseCase listProjectMembersUseCase;
    @MockitoBean private AddProjectMemberUseCase addProjectMemberUseCase;
    @MockitoBean private UpdateProjectMemberRoleUseCase updateProjectMemberRoleUseCase;
    @MockitoBean private RemoveProjectMemberUseCase removeProjectMemberUseCase;
    @MockitoBean private TransferProjectOwnershipUseCase transferProjectOwnershipUseCase;
    @MockitoBean private RegisterServiceUseCase registerServiceUseCase;
    @MockitoBean private GetServiceUseCase getServiceUseCase;
    @MockitoBean private ListServicesUseCase listServicesUseCase;
    @MockitoBean private UpdateServiceUseCase updateServiceUseCase;
    @MockitoBean private EnableServiceUseCase enableServiceUseCase;
    @MockitoBean private DisableServiceUseCase disableServiceUseCase;
    @MockitoBean private ArchiveServiceUseCase archiveServiceUseCase;
    @MockitoBean private GenerateServiceCredentialUseCase generateCredentialUseCase;
    @MockitoBean private ListServiceCredentialsUseCase listCredentialsUseCase;
    @MockitoBean private RotateServiceCredentialUseCase rotateCredentialUseCase;
    @MockitoBean private RevokeServiceCredentialUseCase revokeCredentialUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    void unauthenticatedAndServiceApiKeyCallsCannotAccessManagementApis() throws Exception {
        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer iiq_prod_abcdefgh1234.secretvalue"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createProjectReturns201WithLocationHeader() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        when(createProjectUseCase.create(any())).thenReturn(new ProjectResult(
                projectId, "E-Commerce Platform", "e-commerce-platform",
                "Prod monitoring", ProjectStatus.ACTIVE, ProjectRole.OWNER,
                Instant.now(), Instant.now(), null
        ));

        mockMvc.perform(post("/api/v1/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + mintUserJwt(userId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "E-Commerce Platform",
                                  "description": "Prod monitoring"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, Matchers.endsWith("/api/v1/projects/" + projectId)))
                .andExpect(jsonPath("$.currentUserRole").value("OWNER"));
    }

    @Test
    void credentialResponsesSetNoStoreAndErrorsReturnProblemDetails() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID credId = UUID.randomUUID();
        String jwt = mintUserJwt(userId);

        when(generateCredentialUseCase.generate(any())).thenReturn(new GeneratedServiceCredentialResult(
                credId, serviceId, "Prod key", "iiq_prod_abcd1234efgh.secret",
                "iiq_prod_abcd****", CredentialStatus.ACTIVE, Instant.now().plusSeconds(86400), Instant.now()
        ));

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/services/" + serviceId + "/credentials")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Prod key\",\"expiresInDays\":90}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.apiKey").value("iiq_prod_abcd1234efgh.secret"));

        when(getProjectUseCase.getProject(projectId, userId))
                .thenThrow(new ProjectNotFoundException("Project not found"));
        mockMvc.perform(get("/api/v1/projects/" + projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        when(archiveProjectUseCase.archive(projectId, userId))
                .thenThrow(new ProjectAccessDeniedException("Forbidden"));
        mockMvc.perform(post("/api/v1/projects/" + projectId + "/archive")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private String mintUserJwt(UUID subject) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .subject(subject.toString())
                .audience(List.of("incidentiq-api"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .id(UUID.randomUUID().toString())
                .claim("roles", List.of("USER"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims
        )).getTokenValue();
    }
}
