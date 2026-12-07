package com.incidentiq.rag.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.rag.application.command.CreateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.UpdateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.UploadKnowledgeDocumentCommand;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.KnowledgeStatisticsSummary;
import com.incidentiq.rag.application.result.DocumentIngestionResult;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.model.VerificationStatus;
import java.util.List;
import java.util.UUID;

public interface ManageKnowledgeUseCase {

    DocumentIngestionResult createTextDocument(CreateKnowledgeDocumentCommand command);

    DocumentIngestionResult uploadFileDocument(UploadKnowledgeDocumentCommand command);

    PagedResponse<KnowledgeDocument> listDocuments(
            UUID projectId, UUID actingUserId, DocumentType typeFilter, String statusFilter, int page, int size
    );

    KnowledgeDocument getDocument(UUID projectId, UUID documentId, UUID actingUserId);

    KnowledgeDocument updateDocument(UpdateKnowledgeDocumentCommand command);

    DocumentIngestionResult reindexDocument(UUID projectId, UUID documentId, UUID actingUserId);

    KnowledgeDocument verifyDocument(UUID projectId, UUID documentId, UUID actingUserId, VerificationStatus status);

    void deleteDocument(UUID projectId, UUID documentId, UUID actingUserId, String reason);

    List<KnowledgeDocumentVersion> listVersions(UUID projectId, UUID documentId, UUID actingUserId);

    PagedResponse<DocumentChunk> listChunks(UUID projectId, UUID documentId, UUID actingUserId, int page, int size);

    KnowledgeStatisticsSummary getStatistics(UUID projectId, UUID actingUserId);
}
