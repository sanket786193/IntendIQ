package com.incidentiq.rag.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.rag.application.command.CreateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.SearchKnowledgeCommand;
import com.incidentiq.rag.application.command.UpdateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.UpdateProjectRagSettingsCommand;
import com.incidentiq.rag.application.command.UploadKnowledgeDocumentCommand;
import com.incidentiq.rag.application.port.in.ExecuteIndexingUseCase;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.in.SearchKnowledgeUseCase;
import com.incidentiq.rag.application.result.DocumentIngestionResult;
import com.incidentiq.rag.domain.exception.DocumentParsingException;
import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import com.incidentiq.rag.domain.model.VerificationStatus;
import com.incidentiq.rag.infrastructure.web.dto.request.CreateKnowledgeDocumentRequest;
import com.incidentiq.rag.infrastructure.web.dto.request.SearchKnowledgeRequest;
import com.incidentiq.rag.infrastructure.web.dto.request.UpdateKnowledgeDocumentRequest;
import com.incidentiq.rag.infrastructure.web.dto.request.UpdateProjectRagSettingsRequest;
import com.incidentiq.rag.infrastructure.web.dto.response.IndexingJobResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeChunkResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeDocumentIngestionResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeDocumentResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeDocumentVersionResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeSearchApiResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeStatisticsResponse;
import com.incidentiq.rag.infrastructure.web.dto.response.KnowledgeStatisticsResponse.ProjectRagSettingsResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/knowledge")
public class KnowledgeController {

    private final ManageKnowledgeUseCase knowledgeUseCase;
    private final ExecuteIndexingUseCase indexingUseCase;
    private final SearchKnowledgeUseCase searchUseCase;

    public KnowledgeController(
            ManageKnowledgeUseCase knowledgeUseCase,
            ExecuteIndexingUseCase indexingUseCase,
            SearchKnowledgeUseCase searchUseCase
    ) {
        this.knowledgeUseCase = knowledgeUseCase;
        this.indexingUseCase = indexingUseCase;
        this.searchUseCase = searchUseCase;
    }

    @PostMapping("/documents")
    public ResponseEntity<KnowledgeDocumentIngestionResponse> createDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateKnowledgeDocumentRequest request
    ) {
        DocumentIngestionResult res = knowledgeUseCase.createTextDocument(new CreateKnowledgeDocumentCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.serviceId(),
                request.environment(),
                request.title(),
                request.description(),
                DocumentType.fromString(request.documentType()),
                DocumentCategory.fromString(request.category()),
                request.content()
        ));
        return res.deduplicated()
                ? ResponseEntity.ok(KnowledgeDocumentIngestionResponse.from(res))
                : ResponseEntity.accepted().body(KnowledgeDocumentIngestionResponse.from(res));
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<KnowledgeDocumentIngestionResponse> uploadDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "TECHNICAL_DOCUMENT") String documentType,
            @RequestParam(defaultValue = "GENERAL") String category,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String environment
    ) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new DocumentParsingException("Failed to read uploaded file stream", ex);
        }
        DocumentIngestionResult res = knowledgeUseCase.uploadFileDocument(new UploadKnowledgeDocumentCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                serviceId,
                environment,
                title,
                description,
                DocumentType.fromString(documentType),
                DocumentCategory.fromString(category),
                file.getOriginalFilename(),
                file.getContentType(),
                bytes
        ));
        return res.deduplicated()
                ? ResponseEntity.ok(KnowledgeDocumentIngestionResponse.from(res))
                : ResponseEntity.accepted().body(KnowledgeDocumentIngestionResponse.from(res));
    }

    @GetMapping("/documents")
    public ResponseEntity<PagedResponse<KnowledgeDocumentResponse>> listDocuments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) String documentType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        DocumentType typeFilter = (documentType != null && !documentType.isBlank())
                ? DocumentType.fromString(documentType)
                : null;
        PagedResponse<KnowledgeDocument> res = knowledgeUseCase.listDocuments(
                projectId, UUID.fromString(jwt.getSubject()), typeFilter, status, page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(KnowledgeDocumentResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @GetMapping("/documents/{documentId}")
    public ResponseEntity<KnowledgeDocumentResponse> getDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId
    ) {
        return ResponseEntity.ok(KnowledgeDocumentResponse.from(
                knowledgeUseCase.getDocument(projectId, documentId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PatchMapping("/documents/{documentId}")
    public ResponseEntity<KnowledgeDocumentResponse> updateDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId,
            @Valid @RequestBody UpdateKnowledgeDocumentRequest request
    ) {
        DocumentCategory cat = request.category() != null ? DocumentCategory.fromString(request.category()) : null;
        VerificationStatus ver = request.verificationStatus() != null
                ? VerificationStatus.fromString(request.verificationStatus())
                : null;
        return ResponseEntity.ok(KnowledgeDocumentResponse.from(
                knowledgeUseCase.updateDocument(new UpdateKnowledgeDocumentCommand(
                        projectId, documentId, UUID.fromString(jwt.getSubject()),
                        request.serviceId(), request.environment(), request.title(),
                        request.description(), cat, request.content(), ver, request.expectedVersion()
                ))
        ));
    }

    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<Void> deleteDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId,
            @RequestParam(required = false) String reason
    ) {
        knowledgeUseCase.deleteDocument(projectId, documentId, UUID.fromString(jwt.getSubject()), reason);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/documents/{documentId}/versions")
    public ResponseEntity<List<KnowledgeDocumentVersionResponse>> listVersions(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId
    ) {
        return ResponseEntity.ok(
                knowledgeUseCase.listVersions(projectId, documentId, UUID.fromString(jwt.getSubject()))
                        .stream().map(KnowledgeDocumentVersionResponse::from).toList()
        );
    }

    @GetMapping("/documents/{documentId}/chunks")
    public ResponseEntity<PagedResponse<KnowledgeChunkResponse>> listChunks(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PagedResponse<DocumentChunk> res = knowledgeUseCase.listChunks(
                projectId, documentId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(KnowledgeChunkResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @PostMapping("/documents/{documentId}/reindex")
    public ResponseEntity<KnowledgeDocumentIngestionResponse> reindexDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId
    ) {
        return ResponseEntity.accepted().body(KnowledgeDocumentIngestionResponse.from(
                knowledgeUseCase.reindexDocument(projectId, documentId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/documents/{documentId}/verify")
    public ResponseEntity<KnowledgeDocumentResponse> verifyDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID documentId,
            @RequestParam(defaultValue = "VERIFIED") String status
    ) {
        return ResponseEntity.ok(KnowledgeDocumentResponse.from(
                knowledgeUseCase.verifyDocument(
                        projectId, documentId, UUID.fromString(jwt.getSubject()), VerificationStatus.fromString(status)
                )
        ));
    }

    @GetMapping("/indexing-jobs")
    public ResponseEntity<PagedResponse<IndexingJobResponse>> listIndexingJobs(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PagedResponse<IndexingJob> res = indexingUseCase.listJobs(
                projectId, documentId, UUID.fromString(jwt.getSubject()), page, size
        );
        return ResponseEntity.ok(new PagedResponse<>(
                res.content().stream().map(IndexingJobResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        ));
    }

    @GetMapping("/indexing-jobs/{jobId}")
    public ResponseEntity<IndexingJobResponse> getIndexingJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID jobId
    ) {
        return ResponseEntity.ok(IndexingJobResponse.from(
                indexingUseCase.getJob(projectId, jobId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/indexing-jobs/{jobId}/retry")
    public ResponseEntity<IndexingJobResponse> retryIndexingJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID jobId
    ) {
        return ResponseEntity.accepted().body(IndexingJobResponse.from(
                indexingUseCase.retryJob(projectId, jobId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/indexing-jobs/{jobId}/cancel")
    public ResponseEntity<IndexingJobResponse> cancelIndexingJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID jobId,
            @RequestParam(required = false) String reason
    ) {
        return ResponseEntity.ok(IndexingJobResponse.from(
                indexingUseCase.cancelJob(projectId, jobId, UUID.fromString(jwt.getSubject()), reason)
        ));
    }

    @PostMapping("/search")
    public ResponseEntity<KnowledgeSearchApiResponse> searchKnowledge(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody SearchKnowledgeRequest request
    ) {
        RetrievalStrategy strategy = (request.strategy() != null && !request.strategy().isBlank())
                ? RetrievalStrategy.fromString(request.strategy())
                : null;
        Set<DocumentType> types = (request.documentTypes() != null && !request.documentTypes().isEmpty())
                ? request.documentTypes().stream().map(DocumentType::fromString).collect(Collectors.toSet())
                : null;
        return ResponseEntity.ok(KnowledgeSearchApiResponse.from(
                searchUseCase.search(new SearchKnowledgeCommand(
                        projectId,
                        UUID.fromString(jwt.getSubject()),
                        request.query(),
                        strategy,
                        request.serviceId(),
                        request.environment(),
                        types,
                        request.topK()
                ))
        ));
    }

    @GetMapping("/statistics")
    public ResponseEntity<KnowledgeStatisticsResponse> getStatistics(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        return ResponseEntity.ok(KnowledgeStatisticsResponse.from(
                knowledgeUseCase.getStatistics(projectId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @GetMapping("/settings")
    public ResponseEntity<ProjectRagSettingsResponse> getRagSettings(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        return ResponseEntity.ok(ProjectRagSettingsResponse.from(
                searchUseCase.getSettings(projectId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PutMapping("/settings")
    public ResponseEntity<ProjectRagSettingsResponse> updateRagSettings(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody UpdateProjectRagSettingsRequest request
    ) {
        RetrievalStrategy defaultStrategy = (request.defaultStrategy() != null && !request.defaultStrategy().isBlank())
                ? RetrievalStrategy.fromString(request.defaultStrategy())
                : null;
        return ResponseEntity.ok(ProjectRagSettingsResponse.from(
                searchUseCase.updateSettings(new UpdateProjectRagSettingsCommand(
                        projectId,
                        UUID.fromString(jwt.getSubject()),
                        request.ragEnabled(),
                        request.autoIndexIncidents(),
                        defaultStrategy,
                        request.topK()
                ))
        ));
    }
}
