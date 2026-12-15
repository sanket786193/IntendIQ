package com.incidentiq.rag;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.common.response.GlobalExceptionHandler;
import com.incidentiq.config.ClockConfig;
import com.incidentiq.config.CorrelationIdFilter;
import com.incidentiq.project.domain.exception.ProjectAccessDeniedException;
import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.in.SearchKnowledgeUseCase;
import com.incidentiq.rag.application.result.DocumentIngestionResult;
import com.incidentiq.rag.application.result.KnowledgeSearchResponse;
import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.DocumentVersionStatus;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.model.KnowledgeSourceType;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import com.incidentiq.rag.domain.model.VerificationStatus;
import com.incidentiq.rag.infrastructure.web.controller.KnowledgeController;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityConfig;
import com.incidentiq.security.handler.CustomAccessDeniedHandler;
import com.incidentiq.security.handler.CustomAuthenticationEntryPoint;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = KnowledgeController.class)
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
class RagWebSecuritySliceTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;

    @MockitoBean private ManageKnowledgeUseCase knowledgeUseCase;
    @MockitoBean private ExecuteIndexingUseCase indexingUseCase;
    @MockitoBean private SearchKnowledgeUseCase searchUseCase;
    @MockitoBean private RecordAuthAuditUseCase recordAuthAuditUseCase;

    @Test
    @DisplayName("Enforces JWT auth, API key rejection, project RBAC, multipart upload, and bean validation on RAG endpoints")
    void enforcesJwtSecurityAndRbacOnKnowledgeEndpoints() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        UUID viewerId = UUID.randomUUID();
        UUID responderId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        // 1. Unauthenticated & API-Key rejected
        mockMvc.perform(get("/api/v1/projects/{p}/knowledge/documents", projectId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/projects/{p}/knowledge/search", projectId)
                        .header("X-API-Key", "iiq_prod_abcdefghijkl.somekeysecretvalue123456789")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"timeout\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(knowledgeUseCase, indexingUseCase, searchUseCase);

        String viewerJwt = issueToken(viewerId);
        String responderJwt = issueToken(responderId);
        String ownerJwt = issueToken(ownerId);

        // 2. VIEWER searches knowledge -> 200 OK; cannot upload/create -> 403
        when(searchUseCase.search(any())).thenReturn(new KnowledgeSearchResponse(
                RetrievalStrategy.HYBRID, List.of(), 0, 0, false, 5L
        ));
        mockMvc.perform(post("/api/v1/projects/{p}/knowledge/search", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"database pool timeout\",\"strategy\":\"HYBRID\",\"topK\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.strategy").value("HYBRID"));

        when(knowledgeUseCase.createTextDocument(org.mockito.ArgumentMatchers.argThat(c -> viewerId.equals(c.actingUserId()))))
                .thenThrow(new ProjectAccessDeniedException("Viewer cannot create knowledge documents"));
        mockMvc.perform(post("/api/v1/projects/{p}/knowledge/documents", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Runbook\",\"documentType\":\"RUNBOOK\",\"content\":\"Step 1\"}"))
                .andExpect(status().isForbidden());

        // 3. RESPONDER uploads multipart Markdown file -> 202 Accepted
        Instant now = Instant.now();
        KnowledgeDocument doc = KnowledgeDocument.createNew(
                docId, projectId, null, "PRODUCTION", "DB Runbook", "Desc", DocumentType.RUNBOOK,
                KnowledgeSourceType.FILE_UPLOAD, DocumentCategory.DATABASE, null, "db.md",
                "chk-1", VerificationStatus.UNVERIFIED, responderId, now
        );
        KnowledgeDocumentVersion ver = new KnowledgeDocumentVersion(
                UUID.randomUUID(), projectId, docId, 1, "chk-1", "MARKDOWN", "Step 1",
                Map.of(), "test:m:64:v1", 64, "v1", DocumentVersionStatus.PENDING, now, null
        );
        IndexingJob job = IndexingJob.createQueued(UUID.randomUUID(), projectId, docId, ver.id(), null, 3, now);
        when(knowledgeUseCase.uploadFileDocument(any())).thenReturn(new DocumentIngestionResult(doc, ver, job, false));

        MockMultipartFile file = new MockMultipartFile("file", "db.md", "text/markdown",
                "# DB Runbook\nInspect pg_stat_activity".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/projects/{p}/knowledge/documents/upload", projectId)
                        .file(file)
                        .param("documentType", "RUNBOOK")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + responderJwt))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.indexingJob.status").value("QUEUED"));

        // 4. OWNER deletes document -> 204; updates RAG settings -> 200
        mockMvc.perform(delete("/api/v1/projects/{p}/knowledge/documents/{d}", projectId, docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt))
                .andExpect(status().isNoContent());

        when(searchUseCase.updateSettings(any())).thenReturn(new ProjectRagSettings(
                projectId, true, true, RetrievalStrategy.HYBRID, 5, ownerId, now, now, 1L
        ));
        mockMvc.perform(put("/api/v1/projects/{p}/knowledge/settings", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ragEnabled\":true,\"defaultStrategy\":\"HYBRID\",\"topK\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultStrategy").value("HYBRID"));

        // 5. Validation error on blank search query -> 400
        mockMvc.perform(post("/api/v1/projects/{p}/knowledge/search", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapsMaxUploadSizeExceededExceptionToPayloadTooLarge() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(knowledgeUseCase.uploadFileDocument(any()))
                .thenThrow(new org.springframework.web.multipart.MaxUploadSizeExceededException(10_485_760L));

        var file = new org.springframework.mock.web.MockMultipartFile(
                "file", "large-runbook.md", "text/markdown", "# Large Runbook".getBytes());

        mockMvc.perform(multipart("/api/v1/projects/{projectId}/knowledge/documents/upload", projectId)
                        .file(file)
                        .header("Authorization", "Bearer " + issueToken(userId)))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.detail").value("Uploaded payload exceeds maximum allowed size"));
    }

    private String issueToken(UUID userId) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("incidentiq")
                .audience(List.of("incidentiq-api"))
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("email", "user@incidentiq.dev")
                .claim("roles", List.of("ROLE_MEMBER"))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }
}
