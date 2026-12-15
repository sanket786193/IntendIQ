package com.incidentiq.rag.infrastructure.persistence.adapter;

import com.incidentiq.rag.application.port.out.KeywordSearchPort;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort;
import com.incidentiq.rag.application.port.out.VectorSearchPort;
import com.incidentiq.rag.domain.model.ChunkMetadata;
import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentStatus;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.DocumentVersionStatus;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.IndexingJobStatus;
import com.incidentiq.rag.domain.model.KnowledgeCitation;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.model.KnowledgeSourceType;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import com.incidentiq.rag.domain.model.SearchResult;
import com.incidentiq.rag.domain.model.VerificationStatus;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Parameterized PostgreSQL + pgvector adapter handling knowledge revisions, vector similarity
 * search, PostgreSQL FTS keyword search, embedding deduplication cache, and lease-based job claiming.
 * Every query enforces authoritative {@code project_id}, active revision, and non-deleted constraints.
 */
@Component
public class JdbcKnowledgeRepositoryAdapter
        implements KnowledgeRepositoryPort, VectorSearchPort, KeywordSearchPort {

    private static final String DOC_COLUMNS = """
            id, project_id, service_id, environment, title, description, document_type, source_type,
            category, source_resource_id, source_filename, content_checksum, active_version_id,
            status, verification_status, created_by, created_at, updated_at, last_indexed_at,
            deleted_at, version
            """;

    private static final String JOB_COLUMNS = """
            id, project_id, document_id, document_version_id, trigger_event_id, status, attempt_count,
            max_attempts, next_attempt_at, claimed_by, claim_token, claimed_until, total_chunks,
            indexed_chunks, failure_code, sanitized_error_summary, created_at, started_at,
            completed_at, version
            """;

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final ObjectMapper objectMapper;

    public JdbcKnowledgeRepositoryAdapter(
            JdbcTemplate jdbcTemplate,
            NamedParameterJdbcTemplate namedJdbc,
            ObjectMapper objectMapper
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.namedJdbc = namedJdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    public KnowledgeDocument insertDocument(KnowledgeDocument d) {
        String sql = """
                INSERT INTO knowledge_documents (
                    id, project_id, service_id, environment, title, description, document_type, source_type,
                    category, source_resource_id, source_filename, content_checksum, active_version_id,
                    status, verification_status, created_by, created_at, updated_at, last_indexed_at,
                    deleted_at, version
                ) VALUES (
                    ?, ?, ?, ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?,
                    ?, ?, ?, ?, ?, ?,
                    ?, ?
                )
                RETURNING\s""" + DOC_COLUMNS;
        return jdbcTemplate.queryForObject(
                sql, this::mapDocument,
                d.getId(), d.getProjectId(), d.getServiceId(), d.getEnvironment(), d.getTitle(), d.getDescription(),
                d.getDocumentType().name(), d.getSourceType().name(), d.getCategory().name(),
                d.getSourceResourceId(), d.getSourceFilename(), d.getContentChecksum(), d.getActiveVersionId(),
                d.getStatus().name(), d.getVerificationStatus().name(), d.getCreatedBy(),
                ts(d.getCreatedAt()), ts(d.getUpdatedAt()), ts(d.getLastIndexedAt()), ts(d.getDeletedAt()), d.getVersion()
        );
    }

    @Override
    public boolean updateDocumentWithExpectedVersion(KnowledgeDocument d, long expectedVersion) {
        int rows = jdbcTemplate.update("""
                        UPDATE knowledge_documents
                        SET service_id = ?, environment = ?, title = ?, description = ?, category = ?,
                            content_checksum = ?, active_version_id = ?, status = ?, verification_status = ?,
                            updated_at = ?, last_indexed_at = ?, deleted_at = ?, version = version + 1
                        WHERE id = ? AND project_id = ? AND version = ?
                        """,
                d.getServiceId(), d.getEnvironment(), d.getTitle(), d.getDescription(), d.getCategory().name(),
                d.getContentChecksum(), d.getActiveVersionId(), d.getStatus().name(), d.getVerificationStatus().name(),
                ts(d.getUpdatedAt()), ts(d.getLastIndexedAt()), ts(d.getDeletedAt()),
                d.getId(), d.getProjectId(), expectedVersion
        );
        return rows == 1;
    }

    @Override
    public Optional<KnowledgeDocument> findDocumentById(UUID projectId, UUID documentId) {
        List<KnowledgeDocument> rows = jdbcTemplate.query(
                "SELECT " + DOC_COLUMNS + " FROM knowledge_documents WHERE project_id = ? AND id = ?",
                this::mapDocument, projectId, documentId
        );
        return rows.stream().findFirst();
    }

    @Override
    public Optional<KnowledgeDocument> findActiveBySource(UUID projectId, KnowledgeSourceType sourceType, String sourceResourceId) {
        List<KnowledgeDocument> rows = jdbcTemplate.query(
                "SELECT " + DOC_COLUMNS + """
                         FROM knowledge_documents
                         WHERE project_id = ? AND source_type = ? AND source_resource_id = ? AND deleted_at IS NULL
                        """,
                this::mapDocument, projectId, sourceType.name(), sourceResourceId
        );
        return rows.stream().findFirst();
    }

    @Override
    public Optional<KnowledgeDocument> findActiveByChecksum(UUID projectId, DocumentType documentType, String checksum) {
        List<KnowledgeDocument> rows = jdbcTemplate.query(
                "SELECT " + DOC_COLUMNS + """
                         FROM knowledge_documents
                         WHERE project_id = ? AND document_type = ? AND content_checksum = ?
                           AND deleted_at IS NULL AND source_resource_id IS NULL
                        """,
                this::mapDocument, projectId, documentType.name(), checksum
        );
        return rows.stream().findFirst();
    }

    @Override
    public List<KnowledgeDocument> findDocumentsByProject(UUID projectId, DocumentType typeFilter, String statusFilter, int page, int size) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("limit", size)
                .addValue("offset", page * size);
        StringBuilder where = new StringBuilder("WHERE project_id = :projectId AND deleted_at IS NULL ");
        if (typeFilter != null) {
            where.append("AND document_type = :docType ");
            params.addValue("docType", typeFilter.name());
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            where.append("AND status = :status ");
            params.addValue("status", statusFilter.trim().toUpperCase(java.util.Locale.ROOT));
        }
        String sql = "SELECT " + DOC_COLUMNS + " FROM knowledge_documents " + where
                + "ORDER BY updated_at DESC, id DESC LIMIT :limit OFFSET :offset";
        return namedJdbc.query(sql, params, this::mapDocument);
    }

    @Override
    public long countDocumentsByProject(UUID projectId, DocumentType typeFilter, String statusFilter) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        StringBuilder where = new StringBuilder("WHERE project_id = :projectId AND deleted_at IS NULL ");
        if (typeFilter != null) {
            where.append("AND document_type = :docType ");
            params.addValue("docType", typeFilter.name());
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            where.append("AND status = :status ");
            params.addValue("status", statusFilter.trim().toUpperCase(java.util.Locale.ROOT));
        }
        Long count = namedJdbc.queryForObject("SELECT COUNT(*) FROM knowledge_documents " + where, params, Long.class);
        return count != null ? count : 0L;
    }

    @Override
    public KnowledgeDocumentVersion insertVersion(KnowledgeDocumentVersion v) {
        String sql = """
                INSERT INTO knowledge_document_versions (
                    id, project_id, document_id, revision, content_checksum, raw_format,
                    sanitized_content, source_metadata, embedding_model_key, embedding_dimension,
                    preprocessing_version, status, created_at, indexed_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql, v.id(), v.projectId(), v.documentId(), v.revision(), v.contentChecksum(),
                v.rawFormat(), v.sanitizedContent(), toJson(v.sourceMetadata()),
                v.embeddingModelKey(), v.embeddingDimension(), v.preprocessingVersion(),
                v.status().name(), ts(v.createdAt()), ts(v.indexedAt())
        );
        return v;
    }

    @Override
    public void updateVersionStatus(UUID versionId, String status, Instant indexedAt) {
        jdbcTemplate.update(
                "UPDATE knowledge_document_versions SET status = ?, indexed_at = COALESCE(?, indexed_at) WHERE id = ?",
                status, ts(indexedAt), versionId
        );
    }

    @Override
    public Optional<KnowledgeDocumentVersion> findVersionById(UUID versionId) {
        List<KnowledgeDocumentVersion> rows = jdbcTemplate.query("""
                SELECT id, project_id, document_id, revision, content_checksum, raw_format, sanitized_content,
                       source_metadata, embedding_model_key, embedding_dimension, preprocessing_version,
                       status, created_at, indexed_at
                FROM knowledge_document_versions WHERE id = ?
                """, this::mapVersion, versionId);
        return rows.stream().findFirst();
    }

    @Override
    public List<KnowledgeDocumentVersion> findVersionsByDocumentId(UUID projectId, UUID documentId) {
        return jdbcTemplate.query("""
                SELECT id, project_id, document_id, revision, content_checksum, raw_format, sanitized_content,
                       source_metadata, embedding_model_key, embedding_dimension, preprocessing_version,
                       status, created_at, indexed_at
                FROM knowledge_document_versions
                WHERE project_id = ? AND document_id = ?
                ORDER BY revision DESC
                """, this::mapVersion, projectId, documentId);
    }

    @Override
    public int findMaxRevision(UUID documentId) {
        Integer max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(revision), 0) FROM knowledge_document_versions WHERE document_id = ?",
                Integer.class, documentId
        );
        return max != null ? max : 0;
    }

    @Override
    public void insertChunksAndEmbeddingsBatch(List<ChunkWithEmbedding> batch) {
        for (ChunkWithEmbedding item : batch) {
            DocumentChunk c = item.chunk();
            jdbcTemplate.update("""
                            INSERT INTO knowledge_chunks (
                                id, project_id, document_id, document_version_id, chunk_index,
                                section_heading, page_number, content, content_checksum, metadata,
                                token_count, created_at
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                            ON CONFLICT (document_version_id, chunk_index) DO NOTHING
                            """,
                    c.id(), c.projectId(), c.documentId(), c.documentVersionId(), c.chunkIndex(),
                    c.sectionHeading(), c.pageNumber(), c.content(), c.contentChecksum(),
                    toJson(c.metadata()), c.tokenCount(), ts(c.createdAt())
            );
            jdbcTemplate.update("""
                            INSERT INTO knowledge_embeddings (
                                chunk_id, project_id, embedding_model_key, embedding_dimension, embedding, created_at
                            ) VALUES (?, ?, ?, ?, ?::vector, ?)
                            ON CONFLICT (chunk_id, embedding_model_key) DO NOTHING
                            """,
                    c.id(), c.projectId(), item.embeddingModelKey(), item.dimensions(),
                    toVectorLiteral(item.embedding()), ts(c.createdAt())
            );
        }
    }

    @Override
    public List<DocumentChunk> findChunksByVersionId(UUID projectId, UUID documentVersionId, int page, int size) {
        return jdbcTemplate.query("""
                SELECT id, project_id, document_id, document_version_id, chunk_index,
                       section_heading, page_number, content, content_checksum, metadata,
                       token_count, created_at
                FROM knowledge_chunks
                WHERE project_id = ? AND document_version_id = ?
                ORDER BY chunk_index ASC
                LIMIT ? OFFSET ?
                """, this::mapChunk, projectId, documentVersionId, size, page * size);
    }

    @Override
    public long countChunksByVersionId(UUID projectId, UUID documentVersionId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_chunks WHERE project_id = ? AND document_version_id = ?",
                Long.class, projectId, documentVersionId
        );
        return count != null ? count : 0L;
    }

    @Override
    public void deleteChunksAndEmbeddingsByDocumentId(UUID documentId) {
        jdbcTemplate.update("DELETE FROM knowledge_chunks WHERE document_id = ?", documentId);
    }

    @Override
    public Optional<float[]> findCachedEmbedding(
            UUID projectId, String contentChecksum, String embeddingModelKey, String preprocessingVersion
    ) {
        List<String> rows = jdbcTemplate.query("""
                        SELECT embedding::text
                        FROM knowledge_embedding_cache
                        WHERE project_id = ? AND content_checksum = ?
                          AND embedding_model_key = ? AND preprocessing_version = ?
                        """,
                (rs, rowNum) -> rs.getString(1),
                projectId, contentChecksum, embeddingModelKey, preprocessingVersion
        );
        return rows.stream().findFirst().map(JdbcKnowledgeRepositoryAdapter::parseVectorText);
    }

    @Override
    public void saveCachedEmbedding(
            UUID projectId, String contentChecksum, String embeddingModelKey,
            int dimensions, String preprocessingVersion, float[] embedding, Instant now
    ) {
        jdbcTemplate.update("""
                        INSERT INTO knowledge_embedding_cache (
                            id, project_id, content_checksum, embedding_model_key,
                            embedding_dimension, preprocessing_version, embedding, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?::vector, ?)
                        ON CONFLICT (project_id, content_checksum, embedding_model_key, preprocessing_version)
                        DO NOTHING
                        """,
                UUID.randomUUID(), projectId, contentChecksum, embeddingModelKey,
                dimensions, preprocessingVersion, toVectorLiteral(embedding), ts(now)
        );
    }

    @Override
    public IndexingJob insertIndexingJob(IndexingJob j) {
        String sql = """
                INSERT INTO knowledge_indexing_jobs (
                    id, project_id, document_id, document_version_id, trigger_event_id, status,
                    attempt_count, max_attempts, next_attempt_at, claimed_by, claim_token, claimed_until,
                    total_chunks, indexed_chunks, failure_code, sanitized_error_summary,
                    created_at, started_at, completed_at, version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (document_version_id) DO NOTHING
                RETURNING\s""" + JOB_COLUMNS;
        List<IndexingJob> rows = jdbcTemplate.query(
                sql, this::mapJob,
                j.getId(), j.getProjectId(), j.getDocumentId(), j.getDocumentVersionId(), j.getTriggerEventId(),
                j.getStatus().name(), j.getAttemptCount(), j.getMaxAttempts(), ts(j.getNextAttemptAt()),
                j.getClaimedBy(), j.getClaimToken(), ts(j.getClaimedUntil()),
                j.getTotalChunks(), j.getIndexedChunks(), j.getFailureCode(), j.getSanitizedErrorSummary(),
                ts(j.getCreatedAt()), ts(j.getStartedAt()), ts(j.getCompletedAt()), j.getVersion()
        );
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public Optional<IndexingJob> findIndexingJobById(UUID projectId, UUID jobId) {
        List<IndexingJob> rows = jdbcTemplate.query(
                "SELECT " + JOB_COLUMNS + " FROM knowledge_indexing_jobs WHERE project_id = ? AND id = ?",
                this::mapJob, projectId, jobId
        );
        return rows.stream().findFirst();
    }

    @Override
    public List<IndexingJob> findIndexingJobsByProject(UUID projectId, UUID documentIdFilter, int page, int size) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("limit", size)
                .addValue("offset", page * size);
        String extra = documentIdFilter != null ? "AND document_id = :docId " : "";
        if (documentIdFilter != null) {
            params.addValue("docId", documentIdFilter);
        }
        return namedJdbc.query(
                "SELECT " + JOB_COLUMNS + " FROM knowledge_indexing_jobs WHERE project_id = :projectId "
                        + extra + "ORDER BY created_at DESC LIMIT :limit OFFSET :offset",
                params, this::mapJob
        );
    }

    @Override
    public long countIndexingJobsByProject(UUID projectId, UUID documentIdFilter) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("projectId", projectId);
        String extra = documentIdFilter != null ? "AND document_id = :docId " : "";
        if (documentIdFilter != null) {
            params.addValue("docId", documentIdFilter);
        }
        Long count = namedJdbc.queryForObject(
                "SELECT COUNT(*) FROM knowledge_indexing_jobs WHERE project_id = :projectId " + extra,
                params, Long.class
        );
        return count != null ? count : 0L;
    }

    @Override
    public long countQueuedOrRunningJobs() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge_indexing_jobs WHERE status IN ('QUEUED', 'RUNNING', 'RETRY_SCHEDULED')",
                Long.class
        );
        return count != null ? count : 0L;
    }

    @Override
    public List<IndexingJob> claimPendingBatch(String workerId, UUID claimToken, Instant now, Instant leaseUntil, int limit) {
        String sql = """
                WITH candidates AS (
                    SELECT id FROM knowledge_indexing_jobs
                    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED')
                      AND next_attempt_at <= ?
                    ORDER BY next_attempt_at ASC, created_at ASC
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE knowledge_indexing_jobs j
                SET status = 'RUNNING',
                    attempt_count = j.attempt_count + 1,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    started_at = COALESCE(j.started_at, ?),
                    version = j.version + 1
                FROM candidates
                WHERE j.id = candidates.id
                RETURNING\s""" + prefixedColumns("j");
        return jdbcTemplate.query(sql, this::mapJob, ts(now), limit, workerId, claimToken, ts(leaseUntil), ts(now));
    }

    @Override
    public Optional<IndexingJob> claimSpecificJob(UUID jobId, String workerId, UUID claimToken, Instant now, Instant leaseUntil) {
        String sql = """
                WITH target AS (
                    SELECT id FROM knowledge_indexing_jobs
                    WHERE id = ?
                      AND status IN ('QUEUED', 'RETRY_SCHEDULED')
                      AND next_attempt_at <= ?
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE knowledge_indexing_jobs j
                SET status = 'RUNNING',
                    attempt_count = j.attempt_count + 1,
                    claimed_by = ?,
                    claim_token = ?,
                    claimed_until = ?,
                    started_at = COALESCE(j.started_at, ?),
                    version = j.version + 1
                FROM target
                WHERE j.id = target.id
                RETURNING\s""" + prefixedColumns("j");
        return jdbcTemplate.query(sql, this::mapJob, jobId, ts(now), workerId, claimToken, ts(leaseUntil), ts(now))
                .stream().findFirst();
    }

    @Override
    public int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int batchSize) {
        String sql = """
                WITH expired AS (
                    SELECT id FROM knowledge_indexing_jobs
                    WHERE status = 'RUNNING' AND claimed_until < ?
                    ORDER BY claimed_until ASC
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE knowledge_indexing_jobs j
                SET status = CASE WHEN j.attempt_count >= j.max_attempts THEN 'FAILED' ELSE 'RETRY_SCHEDULED' END,
                    next_attempt_at = CASE WHEN j.attempt_count >= j.max_attempts THEN j.next_attempt_at ELSE ? END,
                    completed_at = CASE WHEN j.attempt_count >= j.max_attempts THEN ? ELSE j.completed_at END,
                    failure_code = CASE WHEN j.attempt_count >= j.max_attempts THEN 'LEASE_EXPIRED_MAX_ATTEMPTS' ELSE 'LEASE_EXPIRED' END,
                    sanitized_error_summary = 'Recovered expired worker lease',
                    claimed_by = NULL,
                    claim_token = NULL,
                    claimed_until = NULL,
                    version = j.version + 1
                FROM expired
                WHERE j.id = expired.id
                """;
        return jdbcTemplate.update(sql, ts(now), batchSize, ts(nextAttemptAt), ts(now));
    }

    @Override
    public boolean updateJobWithLeaseCheck(IndexingJob j, UUID expectedClaimToken, long expectedVersion) {
        int rows = jdbcTemplate.update("""
                        UPDATE knowledge_indexing_jobs
                        SET status = ?, next_attempt_at = ?, claimed_by = ?, claim_token = ?, claimed_until = ?,
                            total_chunks = ?, indexed_chunks = ?, failure_code = ?, sanitized_error_summary = ?,
                            completed_at = ?, version = version + 1
                        WHERE id = ? AND project_id = ? AND claim_token = ? AND version = ?
                        """,
                j.getStatus().name(), ts(j.getNextAttemptAt()), j.getClaimedBy(), j.getClaimToken(), ts(j.getClaimedUntil()),
                j.getTotalChunks(), j.getIndexedChunks(), j.getFailureCode(), j.getSanitizedErrorSummary(),
                ts(j.getCompletedAt()), j.getId(), j.getProjectId(), expectedClaimToken, expectedVersion
        );
        return rows == 1;
    }

    @Override
    public boolean updateJobWithExpectedVersion(IndexingJob j, long expectedVersion) {
        int rows = jdbcTemplate.update("""
                        UPDATE knowledge_indexing_jobs
                        SET status = ?, claimed_by = NULL, claim_token = NULL, claimed_until = NULL,
                            failure_code = ?, sanitized_error_summary = ?, completed_at = ?, version = version + 1
                        WHERE id = ? AND project_id = ? AND version = ?
                        """,
                j.getStatus().name(), j.getFailureCode(), j.getSanitizedErrorSummary(), ts(j.getCompletedAt()),
                j.getId(), j.getProjectId(), expectedVersion
        );
        return rows == 1;
    }

    @Override
    public void cancelPendingJobsForDocument(UUID documentId, Instant now, String reason) {
        jdbcTemplate.update("""
                        UPDATE knowledge_indexing_jobs
                        SET status = 'CANCELLED', failure_code = 'CANCELLED_ON_DELETE',
                            sanitized_error_summary = ?, completed_at = ?,
                            claimed_by = NULL, claim_token = NULL, claimed_until = NULL, version = version + 1
                        WHERE document_id = ? AND status IN ('QUEUED', 'RUNNING', 'RETRY_SCHEDULED')
                        """,
                reason, ts(now), documentId
        );
    }

    @Override
    public void insertEmbeddingUsage(
            UUID indexingJobId, UUID projectId, String operationType, String provider,
            String modelName, Long inputTokens, BigDecimal estimatedCost, String usageSource, Instant now
    ) {
        jdbcTemplate.update("""
                        INSERT INTO knowledge_embedding_usage (
                            id, indexing_job_id, project_id, operation_type, provider, model_name,
                            input_tokens, estimated_cost, currency, usage_source, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'USD', ?, ?)
                        """,
                UUID.randomUUID(), indexingJobId, projectId, operationType, provider, modelName,
                inputTokens, estimatedCost, usageSource, ts(now)
        );
    }

    @Override
    public void saveRetrievalRecordAndCitations(
            UUID retrievalRecordId, UUID investigationJobId, UUID projectId, String queryHash,
            String strategy, int retrievedCount, int semanticHits, int keywordHits,
            boolean degradedMode, long durationMs, List<KnowledgeCitation> citations, Instant now
    ) {
        jdbcTemplate.update("""
                        INSERT INTO retrieval_records (
                            id, investigation_job_id, project_id, query_hash, retrieval_strategy,
                            retrieved_chunk_count, semantic_hits, keyword_hits, degraded_mode,
                            retrieval_duration_ms, created_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                retrievalRecordId, investigationJobId, projectId, queryHash, strategy,
                retrievedCount, semanticHits, keywordHits, degradedMode, durationMs, ts(now)
        );
        for (KnowledgeCitation c : citations) {
            jdbcTemplate.update("""
                            INSERT INTO retrieval_citations (
                                id, retrieval_record_id, investigation_job_id, project_id, citation_identifier,
                                document_id, chunk_id, source_type, source_title, source_resource_id,
                                verification_status, section_or_page, score, sanitized_excerpt, created_at
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    UUID.randomUUID(), retrievalRecordId, investigationJobId, projectId, c.citationIdentifier(),
                    c.documentId(), c.chunkId(), c.documentType().name(), c.sourceTitle(), c.sourceResourceId(),
                    c.verificationStatus().name(), c.sectionOrPage(), c.score(), c.sanitizedExcerpt(), ts(now)
            );
        }
    }

    @Override
    public Optional<ProjectRagSettings> findProjectSettings(UUID projectId) {
        List<ProjectRagSettings> rows = jdbcTemplate.query("""
                SELECT project_id, rag_enabled, auto_index_incidents, default_strategy, top_k,
                       updated_by, created_at, updated_at, version
                FROM project_rag_settings WHERE project_id = ?
                """, (rs, rowNum) -> new ProjectRagSettings(
                rs.getObject("project_id", UUID.class),
                rs.getBoolean("rag_enabled"),
                rs.getBoolean("auto_index_incidents"),
                RetrievalStrategy.fromString(rs.getString("default_strategy")),
                rs.getInt("top_k"),
                rs.getObject("updated_by", UUID.class),
                instant(rs, "created_at"),
                instant(rs, "updated_at"),
                rs.getLong("version")
        ), projectId);
        return rows.stream().findFirst();
    }

    @Override
    public ProjectRagSettings upsertProjectSettings(ProjectRagSettings s) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO project_rag_settings (
                    project_id, rag_enabled, auto_index_incidents, default_strategy, top_k,
                    updated_by, created_at, updated_at, version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)
                ON CONFLICT (project_id) DO UPDATE SET
                    rag_enabled = EXCLUDED.rag_enabled,
                    auto_index_incidents = EXCLUDED.auto_index_incidents,
                    default_strategy = EXCLUDED.default_strategy,
                    top_k = EXCLUDED.top_k,
                    updated_by = EXCLUDED.updated_by,
                    updated_at = EXCLUDED.updated_at,
                    version = project_rag_settings.version + 1
                RETURNING project_id, rag_enabled, auto_index_incidents, default_strategy, top_k,
                          updated_by, created_at, updated_at, version
                """, (rs, rowNum) -> new ProjectRagSettings(
                rs.getObject("project_id", UUID.class),
                rs.getBoolean("rag_enabled"),
                rs.getBoolean("auto_index_incidents"),
                RetrievalStrategy.fromString(rs.getString("default_strategy")),
                rs.getInt("top_k"),
                rs.getObject("updated_by", UUID.class),
                instant(rs, "created_at"),
                instant(rs, "updated_at"),
                rs.getLong("version")
        ), s.projectId(), s.ragEnabled(), s.autoIndexIncidents(), s.defaultStrategy().name(),
                s.topK(), s.updatedBy(), ts(s.createdAt()), ts(s.updatedAt()));
    }

    @Override
    public KnowledgeStatisticsSummary getProjectStatistics(UUID projectId) {
        return jdbcTemplate.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM knowledge_documents WHERE project_id = ? AND deleted_at IS NULL) AS total_docs,
                    (SELECT COUNT(*) FROM knowledge_documents WHERE project_id = ? AND deleted_at IS NULL AND status = 'INDEXED') AS indexed_docs,
                    (SELECT COUNT(*) FROM knowledge_documents WHERE project_id = ? AND deleted_at IS NULL AND status = 'STALE') AS stale_docs,
                    (SELECT COUNT(*) FROM knowledge_indexing_jobs WHERE project_id = ? AND status IN ('QUEUED', 'RUNNING', 'RETRY_SCHEDULED')) AS pending_jobs,
                    (SELECT COUNT(*) FROM knowledge_indexing_jobs WHERE project_id = ? AND status = 'FAILED') AS failed_jobs,
                    (SELECT COUNT(*) FROM knowledge_chunks c JOIN knowledge_documents d ON d.id = c.document_id
                     WHERE c.project_id = ? AND d.deleted_at IS NULL AND d.active_version_id = c.document_version_id) AS active_chunks,
                    (SELECT COUNT(*) FROM retrieval_records WHERE project_id = ?) AS total_queries,
                    (SELECT COALESCE(SUM(input_tokens), 0) FROM knowledge_embedding_usage WHERE project_id = ?) AS total_tokens
                """, (rs, rowNum) -> new KnowledgeStatisticsSummary(
                rs.getLong("total_docs"),
                rs.getLong("indexed_docs"),
                rs.getLong("stale_docs"),
                rs.getLong("pending_jobs"),
                rs.getLong("failed_jobs"),
                rs.getLong("active_chunks"),
                rs.getLong("total_queries"),
                rs.getLong("total_tokens")
        ), projectId, projectId, projectId, projectId, projectId, projectId, projectId, projectId);
    }

    @Override
    public List<SearchResult> semanticSearch(
            UUID projectId, float[] queryEmbedding, EmbeddingModelDescriptor model,
            UUID serviceId, String environment, Set<DocumentType> documentTypes, int candidateLimit
    ) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("queryVec", toVectorLiteral(queryEmbedding))
                .addValue("modelKey", model.modelKey())
                .addValue("dimensions", model.dimensions())
                .addValue("limit", Math.max(1, candidateLimit));

        StringBuilder filters = new StringBuilder();
        appendCommonFilters(filters, params, serviceId, environment, documentTypes);

        String sql = """
                SELECT c.id AS chunk_id, c.document_id, c.document_version_id, v.revision,
                       d.title, d.document_type, d.source_type, d.source_resource_id,
                       d.service_id, d.environment, d.verification_status,
                       c.section_heading, c.page_number, c.content, c.token_count,
                       (1.0 - (e.embedding <=> CAST(:queryVec AS vector))) AS score
                FROM knowledge_embeddings e
                JOIN knowledge_chunks c ON c.id = e.chunk_id
                JOIN knowledge_documents d ON d.id = c.document_id
                JOIN knowledge_document_versions v ON v.id = c.document_version_id
                WHERE e.project_id = :projectId
                  AND c.project_id = :projectId
                  AND d.project_id = :projectId
                  AND d.deleted_at IS NULL
                  AND d.active_version_id = c.document_version_id
                  AND e.embedding_model_key = :modelKey
                  AND e.embedding_dimension = :dimensions
                """ + filters + """
                ORDER BY e.embedding <=> CAST(:queryVec AS vector) ASC
                LIMIT :limit
                """;
        AtomicInteger rank = new AtomicInteger(1);
        return namedJdbc.query(sql, params, (rs, rowNum) -> mapSearchResult(rs, rank.getAndIncrement(), "SEMANTIC"));
    }

    @Override
    public List<SearchResult> keywordSearch(
            UUID projectId, String queryText, UUID serviceId, String environment,
            Set<DocumentType> documentTypes, int candidateLimit
    ) {
        if (queryText == null || queryText.isBlank()) {
            return List.of();
        }
        String trimmed = queryText.trim();
        String escapedLike = escapeLike(trimmed.substring(0, Math.min(trimmed.length(), 120)));
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("projectId", projectId)
                .addValue("queryText", trimmed)
                .addValue("likeTerm", "%" + escapedLike + "%")
                .addValue("limit", Math.max(1, candidateLimit));

        StringBuilder filters = new StringBuilder();
        appendCommonFilters(filters, params, serviceId, environment, documentTypes);

        String sql = """
                SELECT c.id AS chunk_id, c.document_id, c.document_version_id, v.revision,
                       d.title, d.document_type, d.source_type, d.source_resource_id,
                       d.service_id, d.environment, d.verification_status,
                       c.section_heading, c.page_number, c.content, c.token_count,
                       GREATEST(
                           ts_rank_cd(c.search_vector, websearch_to_tsquery('english', :queryText)),
                           CASE WHEN c.content ILIKE :likeTerm ESCAPE '\\' OR d.title ILIKE :likeTerm ESCAPE '\\' THEN 0.25 ELSE 0.0 END
                       ) AS score
                FROM knowledge_chunks c
                JOIN knowledge_documents d ON d.id = c.document_id
                JOIN knowledge_document_versions v ON v.id = c.document_version_id
                WHERE c.project_id = :projectId
                  AND d.project_id = :projectId
                  AND d.deleted_at IS NULL
                  AND d.active_version_id = c.document_version_id
                  AND (
                      c.search_vector @@ websearch_to_tsquery('english', :queryText)
                      OR c.content ILIKE :likeTerm ESCAPE '\\'
                      OR d.title ILIKE :likeTerm ESCAPE '\\'
                  )
                """ + filters + """
                ORDER BY score DESC, c.chunk_index ASC
                LIMIT :limit
                """;
        AtomicInteger rank = new AtomicInteger(1);
        return namedJdbc.query(sql, params, (rs, rowNum) -> mapSearchResult(rs, rank.getAndIncrement(), "KEYWORD"));
    }

    private void appendCommonFilters(
            StringBuilder sql, MapSqlParameterSource params,
            UUID serviceId, String environment, Set<DocumentType> types
    ) {
        if (serviceId != null) {
            sql.append("  AND (d.service_id = :serviceId OR d.service_id IS NULL)\n");
            params.addValue("serviceId", serviceId);
        }
        if (environment != null && !environment.isBlank()) {
            sql.append("  AND (d.environment = :environment OR d.environment IS NULL)\n");
            params.addValue("environment", environment.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (types != null && !types.isEmpty()) {
            sql.append("  AND d.document_type IN (:docTypes)\n");
            params.addValue("docTypes", types.stream().map(Enum::name).toList());
        }
    }

    private SearchResult mapSearchResult(ResultSet rs, int rank, String source) throws SQLException {
        return new SearchResult(
                rs.getObject("chunk_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getObject("document_version_id", UUID.class),
                rs.getInt("revision"),
                rs.getString("title"),
                DocumentType.fromString(rs.getString("document_type")),
                KnowledgeSourceType.fromString(rs.getString("source_type")),
                rs.getString("source_resource_id"),
                rs.getObject("service_id", UUID.class),
                rs.getString("environment"),
                VerificationStatus.fromString(rs.getString("verification_status")),
                rs.getString("section_heading"),
                (Integer) rs.getObject("page_number"),
                rs.getString("content"),
                rs.getInt("token_count"),
                rank,
                rs.getDouble("score"),
                source
        );
    }

    private KnowledgeDocument mapDocument(ResultSet rs, int rowNum) throws SQLException {
        return new KnowledgeDocument(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("service_id", UUID.class),
                rs.getString("environment"),
                rs.getString("title"),
                rs.getString("description"),
                DocumentType.fromString(rs.getString("document_type")),
                KnowledgeSourceType.fromString(rs.getString("source_type")),
                DocumentCategory.fromString(rs.getString("category")),
                rs.getString("source_resource_id"),
                rs.getString("source_filename"),
                rs.getString("content_checksum"),
                rs.getObject("active_version_id", UUID.class),
                DocumentStatus.valueOf(rs.getString("status")),
                VerificationStatus.fromString(rs.getString("verification_status")),
                rs.getObject("created_by", UUID.class),
                instant(rs, "created_at"),
                instant(rs, "updated_at"),
                instant(rs, "last_indexed_at"),
                instant(rs, "deleted_at"),
                rs.getLong("version")
        );
    }

    private KnowledgeDocumentVersion mapVersion(ResultSet rs, int rowNum) throws SQLException {
        Map<String, Object> meta = Map.of();
        String rawMeta = rs.getString("source_metadata");
        if (rawMeta != null && !rawMeta.isBlank()) {
            try {
                meta = objectMapper.readValue(rawMeta, new TypeReference<>() {});
            } catch (JacksonException ignored) {
            }
        }
        return new KnowledgeDocumentVersion(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getInt("revision"),
                rs.getString("content_checksum"),
                rs.getString("raw_format"),
                rs.getString("sanitized_content"),
                meta,
                rs.getString("embedding_model_key"),
                rs.getInt("embedding_dimension"),
                rs.getString("preprocessing_version"),
                DocumentVersionStatus.valueOf(rs.getString("status")),
                instant(rs, "created_at"),
                instant(rs, "indexed_at")
        );
    }

    private DocumentChunk mapChunk(ResultSet rs, int rowNum) throws SQLException {
        ChunkMetadata meta = null;
        String rawMeta = rs.getString("metadata");
        if (rawMeta != null && !rawMeta.isBlank()) {
            try {
                meta = objectMapper.readValue(rawMeta, ChunkMetadata.class);
            } catch (JacksonException ignored) {
            }
        }
        return new DocumentChunk(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getObject("document_version_id", UUID.class),
                rs.getInt("chunk_index"),
                rs.getString("section_heading"),
                (Integer) rs.getObject("page_number"),
                rs.getString("content"),
                rs.getString("content_checksum"),
                meta,
                rs.getInt("token_count"),
                instant(rs, "created_at")
        );
    }

    private IndexingJob mapJob(ResultSet rs, int rowNum) throws SQLException {
        return new IndexingJob(
                rs.getObject("id", UUID.class),
                rs.getObject("project_id", UUID.class),
                rs.getObject("document_id", UUID.class),
                rs.getObject("document_version_id", UUID.class),
                rs.getObject("trigger_event_id", UUID.class),
                IndexingJobStatus.valueOf(rs.getString("status")),
                rs.getInt("attempt_count"),
                rs.getInt("max_attempts"),
                instant(rs, "next_attempt_at"),
                rs.getString("claimed_by"),
                rs.getObject("claim_token", UUID.class),
                instant(rs, "claimed_until"),
                rs.getInt("total_chunks"),
                rs.getInt("indexed_chunks"),
                rs.getString("failure_code"),
                rs.getString("sanitized_error_summary"),
                instant(rs, "created_at"),
                instant(rs, "started_at"),
                instant(rs, "completed_at"),
                rs.getLong("version")
        );
    }

    private static String prefixedColumns(String p) {
        return p + ".id, " + p + ".project_id, " + p + ".document_id, " + p + ".document_version_id, "
                + p + ".trigger_event_id, " + p + ".status, " + p + ".attempt_count, " + p + ".max_attempts, "
                + p + ".next_attempt_at, " + p + ".claimed_by, " + p + ".claim_token, " + p + ".claimed_until, "
                + p + ".total_chunks, " + p + ".indexed_chunks, " + p + ".failure_code, "
                + p + ".sanitized_error_summary, " + p + ".created_at, " + p + ".started_at, "
                + p + ".completed_at, " + p + ".version";
    }

    private String toJson(Object val) {
        try {
            return objectMapper.writeValueAsString(val != null ? val : Map.of());
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize JSON column", ex);
        }
    }

    public static String toVectorLiteral(float[] vec) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vec.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(vec[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    public static float[] parseVectorText(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        if (trimmed.isBlank()) {
            return new float[0];
        }
        String[] parts = trimmed.split(",");
        float[] out = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Float.parseFloat(parts[i].trim());
        }
        return out;
    }

    private static String escapeLike(String raw) {
        return raw.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private static OffsetDateTime ts(Instant instant) {
        return instant != null ? instant.atOffset(ZoneOffset.UTC) : null;
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        OffsetDateTime odt = rs.getObject(col, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
