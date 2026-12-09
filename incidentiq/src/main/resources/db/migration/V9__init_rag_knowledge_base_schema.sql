-- Phase 09: Retrieval-Augmented Generation (RAG), Knowledge Base & pgvector Schema

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE project_rag_settings (
    project_id          UUID        PRIMARY KEY REFERENCES projects (id) ON DELETE CASCADE,
    rag_enabled         BOOLEAN     NOT NULL DEFAULT TRUE,
    auto_index_incidents BOOLEAN    NOT NULL DEFAULT TRUE,
    default_strategy    VARCHAR(30) NOT NULL DEFAULT 'HYBRID',
    top_k               INTEGER     NOT NULL DEFAULT 5,
    updated_by          UUID        REFERENCES users (id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    updated_at          TIMESTAMPTZ NOT NULL,
    version             BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT chk_project_rag_strategy CHECK (default_strategy IN ('SEMANTIC', 'KEYWORD', 'HYBRID')),
    CONSTRAINT chk_project_rag_top_k CHECK (top_k >= 1 AND top_k <= 20)
);

CREATE TABLE knowledge_documents (
    id                   UUID         PRIMARY KEY,
    project_id           UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    service_id           UUID         REFERENCES monitored_services (id) ON DELETE SET NULL,
    environment          VARCHAR(30),
    title                VARCHAR(255) NOT NULL,
    description          TEXT,
    document_type        VARCHAR(50)  NOT NULL,
    source_type          VARCHAR(50)  NOT NULL,
    category             VARCHAR(50),
    source_resource_id   VARCHAR(128),
    source_filename      VARCHAR(255),
    content_checksum     VARCHAR(64)  NOT NULL,
    active_version_id    UUID,
    status               VARCHAR(30)  NOT NULL,
    verification_status  VARCHAR(30)  NOT NULL,
    created_by           UUID         REFERENCES users (id) ON DELETE SET NULL,
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL,
    last_indexed_at      TIMESTAMPTZ,
    deleted_at           TIMESTAMPTZ,
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_knowledge_docs_type CHECK (document_type IN (
        'HISTORICAL_INCIDENT', 'INCIDENT_RESOLUTION', 'POSTMORTEM', 'RUNBOOK',
        'TECHNICAL_DOCUMENT', 'TROUBLESHOOTING_GUIDE', 'MANUAL_KNOWLEDGE'
    )),
    CONSTRAINT chk_knowledge_docs_status CHECK (status IN (
        'PENDING', 'INDEXING', 'INDEXED', 'FAILED', 'STALE', 'DELETED'
    )),
    CONSTRAINT chk_knowledge_docs_verification CHECK (verification_status IN (
        'UNVERIFIED', 'VERIFIED', 'STALE', 'REJECTED'
    ))
);

-- Enforce single active source mapping per project for non-deleted source documents (e.g., historical incidents)
CREATE UNIQUE INDEX uq_knowledge_docs_project_source
    ON knowledge_documents (project_id, source_type, source_resource_id)
    WHERE source_resource_id IS NOT NULL AND deleted_at IS NULL;

-- Prevent accidental duplicate manual runbooks/guides with identical content within a project
CREATE UNIQUE INDEX uq_knowledge_docs_project_checksum
    ON knowledge_documents (project_id, document_type, content_checksum)
    WHERE deleted_at IS NULL AND source_resource_id IS NULL;

CREATE INDEX idx_knowledge_docs_project_active
    ON knowledge_documents (project_id, status, document_type, updated_at DESC)
    WHERE deleted_at IS NULL;

CREATE TABLE knowledge_document_versions (
    id                    UUID         PRIMARY KEY,
    project_id            UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id           UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    revision              INTEGER      NOT NULL,
    content_checksum      VARCHAR(64)  NOT NULL,
    raw_format            VARCHAR(30)  NOT NULL,
    sanitized_content     TEXT         NOT NULL,
    source_metadata       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    embedding_model_key   VARCHAR(200) NOT NULL,
    embedding_dimension   INTEGER      NOT NULL,
    preprocessing_version VARCHAR(50)  NOT NULL,
    status                VARCHAR(30)  NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    indexed_at            TIMESTAMPTZ,
    CONSTRAINT uq_knowledge_doc_version_rev UNIQUE (document_id, revision),
    CONSTRAINT chk_knowledge_doc_ver_status CHECK (status IN (
        'PENDING', 'INDEXING', 'INDEXED', 'FAILED', 'SUPERSEDED', 'DELETED'
    )),
    CONSTRAINT chk_knowledge_doc_ver_dim CHECK (embedding_dimension > 0)
);

CREATE TABLE knowledge_chunks (
    id                  UUID         PRIMARY KEY,
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id         UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    document_version_id UUID         NOT NULL REFERENCES knowledge_document_versions (id) ON DELETE CASCADE,
    chunk_index         INTEGER      NOT NULL,
    section_heading     VARCHAR(255),
    page_number         INTEGER,
    content             TEXT         NOT NULL,
    content_checksum    VARCHAR(64)  NOT NULL,
    metadata            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    token_count         INTEGER      NOT NULL,
    search_vector       TSVECTOR GENERATED ALWAYS AS (
        to_tsvector('english', coalesce(section_heading, '') || ' ' || content)
    ) STORED,
    created_at          TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_knowledge_chunk_index UNIQUE (document_version_id, chunk_index),
    CONSTRAINT chk_knowledge_chunk_index CHECK (chunk_index >= 0),
    CONSTRAINT chk_knowledge_chunk_tokens CHECK (token_count >= 1)
);

CREATE INDEX idx_knowledge_chunks_project_ver
    ON knowledge_chunks (project_id, document_id, document_version_id);

CREATE INDEX idx_knowledge_chunks_fts
    ON knowledge_chunks USING GIN (search_vector);

CREATE TABLE knowledge_embeddings (
    chunk_id            UUID         NOT NULL REFERENCES knowledge_chunks (id) ON DELETE CASCADE,
    project_id          UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    embedding_model_key VARCHAR(200) NOT NULL,
    embedding_dimension INTEGER      NOT NULL,
    embedding           VECTOR       NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (chunk_id, embedding_model_key),
    CONSTRAINT chk_knowledge_emb_dim CHECK (embedding_dimension > 0)
);

CREATE INDEX idx_knowledge_embeddings_project_model
    ON knowledge_embeddings (project_id, embedding_model_key, embedding_dimension);

CREATE TABLE knowledge_embedding_cache (
    id                    UUID         PRIMARY KEY,
    project_id            UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    content_checksum      VARCHAR(64)  NOT NULL,
    embedding_model_key   VARCHAR(200) NOT NULL,
    embedding_dimension   INTEGER      NOT NULL,
    preprocessing_version VARCHAR(50)  NOT NULL,
    embedding             VECTOR       NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_knowledge_emb_cache UNIQUE (project_id, content_checksum, embedding_model_key, preprocessing_version)
);

CREATE TABLE knowledge_indexing_jobs (
    id                      UUID         PRIMARY KEY,
    project_id              UUID         NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    document_id             UUID         NOT NULL REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    document_version_id     UUID         NOT NULL UNIQUE REFERENCES knowledge_document_versions (id) ON DELETE CASCADE,
    trigger_event_id        UUID,
    status                  VARCHAR(30)  NOT NULL,
    attempt_count           INTEGER      NOT NULL DEFAULT 0,
    max_attempts            INTEGER      NOT NULL DEFAULT 3,
    next_attempt_at         TIMESTAMPTZ  NOT NULL,
    claimed_by              VARCHAR(100),
    claim_token             UUID,
    claimed_until           TIMESTAMPTZ,
    total_chunks            INTEGER      NOT NULL DEFAULT 0,
    indexed_chunks          INTEGER      NOT NULL DEFAULT 0,
    failure_code            VARCHAR(100),
    sanitized_error_summary TEXT,
    created_at              TIMESTAMPTZ  NOT NULL,
    started_at              TIMESTAMPTZ,
    completed_at            TIMESTAMPTZ,
    version                 BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_knowledge_job_status CHECK (status IN (
        'QUEUED', 'RUNNING', 'RETRY_SCHEDULED', 'COMPLETED', 'FAILED', 'CANCELLED'
    )),
    CONSTRAINT chk_knowledge_job_attempts CHECK (attempt_count >= 0 AND max_attempts >= 1)
);

CREATE INDEX idx_knowledge_jobs_poll
    ON knowledge_indexing_jobs (status, next_attempt_at ASC, created_at ASC)
    WHERE status IN ('QUEUED', 'RETRY_SCHEDULED');

CREATE INDEX idx_knowledge_jobs_expired_lease
    ON knowledge_indexing_jobs (status, claimed_until ASC)
    WHERE status = 'RUNNING';

CREATE TABLE knowledge_embedding_usage (
    id              UUID           PRIMARY KEY,
    indexing_job_id UUID           REFERENCES knowledge_indexing_jobs (id) ON DELETE SET NULL,
    project_id      UUID           NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    operation_type  VARCHAR(30)    NOT NULL,
    provider        VARCHAR(50)    NOT NULL,
    model_name      VARCHAR(150)   NOT NULL,
    input_tokens    BIGINT,
    estimated_cost  NUMERIC(14, 6),
    currency        VARCHAR(10)    NOT NULL DEFAULT 'USD',
    usage_source    VARCHAR(30)    NOT NULL,
    created_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_knowledge_usage_source CHECK (usage_source IN ('PROVIDER_REPORTED', 'ESTIMATED', 'UNAVAILABLE'))
);

CREATE INDEX idx_knowledge_usage_project
    ON knowledge_embedding_usage (project_id, created_at DESC);

CREATE TABLE retrieval_records (
    id                    UUID        PRIMARY KEY,
    investigation_job_id  UUID        REFERENCES investigation_jobs (id) ON DELETE SET NULL,
    project_id            UUID        NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    query_hash            VARCHAR(64) NOT NULL,
    retrieval_strategy    VARCHAR(50) NOT NULL,
    retrieved_chunk_count INTEGER     NOT NULL,
    semantic_hits         INTEGER     NOT NULL DEFAULT 0,
    keyword_hits          INTEGER     NOT NULL DEFAULT 0,
    degraded_mode         BOOLEAN     NOT NULL DEFAULT FALSE,
    retrieval_duration_ms BIGINT      NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_retrieval_records_project
    ON retrieval_records (project_id, created_at DESC);

CREATE TABLE retrieval_citations (
    id                  UUID             PRIMARY KEY,
    retrieval_record_id UUID             NOT NULL REFERENCES retrieval_records (id) ON DELETE CASCADE,
    investigation_job_id UUID            REFERENCES investigation_jobs (id) ON DELETE SET NULL,
    project_id          UUID             NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    citation_identifier VARCHAR(30)      NOT NULL,
    document_id         UUID             REFERENCES knowledge_documents (id) ON DELETE SET NULL,
    document_version_id UUID             REFERENCES knowledge_document_versions (id) ON DELETE SET NULL,
    chunk_id            UUID             REFERENCES knowledge_chunks (id) ON DELETE SET NULL,
    source_type         VARCHAR(50)      NOT NULL,
    source_title        VARCHAR(255)     NOT NULL,
    source_resource_id  VARCHAR(128),
    verification_status VARCHAR(30)      NOT NULL,
    section_or_page     VARCHAR(255),
    score               DOUBLE PRECISION,
    sanitized_excerpt   TEXT             NOT NULL,
    created_at          TIMESTAMPTZ      NOT NULL,
    CONSTRAINT uq_retrieval_citation_ident UNIQUE (retrieval_record_id, citation_identifier)
);

CREATE INDEX idx_retrieval_citations_job
    ON retrieval_citations (investigation_job_id, citation_identifier ASC);
