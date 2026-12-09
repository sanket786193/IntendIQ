# Knowledge Base & pgvector Schema (`V9__init_rag_knowledge_base_schema.sql`)

Migration file: [V9__init_rag_knowledge_base_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V9__init_rag_knowledge_base_schema.sql)

## Extension & Core Tables
- `CREATE EXTENSION IF NOT EXISTS vector;` (`pgvector/pgvector:pg16`)
- **`project_rag_settings`**: Per-project toggles (`rag_enabled`, `auto_index_incidents`, `default_strategy`, `top_k`).
- **`knowledge_documents`**: Project-scoped logical knowledge items with `service_id`, `environment`, `document_type`, `source_type`, `source_resource_id`, `content_checksum`, `active_version_id`, `status`, `verification_status`, `deleted_at`, and optimistic locking `version`. Unique partial indexes enforce one active source mapping per `(project_id, source_type, source_resource_id)` and deduplicated manual content per `(project_id, document_type, content_checksum)`.
- **`knowledge_document_versions`**: Revisioned sanitized snapshots (`revision`, `raw_format`, `sanitized_content`, `embedding_model_key`, `embedding_dimension`, `preprocessing_version`, `status`).
- **`knowledge_chunks`**: Revision-scoped chunks (`section_heading`, `page_number`, `content`, `content_checksum`, `metadata` JSONB, `token_count`) plus stored generated `TSVECTOR` (`search_vector`) indexed with `GIN`.
- **`knowledge_embeddings`**: `VECTOR` column keyed by `(chunk_id, embedding_model_key)` enforcing `embedding_dimension > 0`, queried strictly with `project_id`, `deleted_at IS NULL`, `d.active_version_id = c.document_version_id`, `embedding_model_key = ?`, and `embedding_dimension = ?`.
- **`knowledge_embedding_cache`**: Deduplicates embeddings across reindexing/revisions via `(project_id, content_checksum, embedding_model_key, preprocessing_version)`.
- **`knowledge_indexing_jobs`**: Lease-based async job queue (`QUEUED`, `RUNNING`, `RETRY_SCHEDULED`, `COMPLETED`, `FAILED`, `CANCELLED`) with `claim_token`, `claimed_until`, `attempt_count`, and sanitized failure summary.
- **`knowledge_embedding_usage`**: Token and estimated cost accounting per project/provider/model.
- **`retrieval_records` & `retrieval_citations`**: Grounded retrieval audit trail linking Phase 08 `investigation_jobs` (`H*` / `K*`) citations to exact `document_id`, `document_version_id`, and `chunk_id`.
