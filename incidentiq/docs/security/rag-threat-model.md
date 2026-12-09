# Phase 09 Messaging Event Contracts & Security Threat Model

## 1. Outbox & Kafka Topics
Implemented in `EventType`, `EventEnvelope`, `MessagingProperties`, and `MessagingTopicConfig`:
- **`KNOWLEDGE_INDEXING_REQUESTED`** (`incidentiq.knowledge-indexing-requested` + `.DLT`): Enqueued inside the knowledge transaction on creation, content change, reindex, retry, or historical incident auto-indexing; consumed by `KafkaKnowledgeIndexingConsumer`.
- **`KNOWLEDGE_INDEXING_COMPLETED`** (`incidentiq.knowledge-indexing-completed`): Emitted when chunks/embeddings commit and version activation succeeds.
- **`KNOWLEDGE_INDEXING_FAILED`** (`incidentiq.knowledge-indexing-failed`): Emitted on terminal indexing failure or exhausted attempts.
- **`KNOWLEDGE_DOCUMENT_DELETED`** (`incidentiq.knowledge-deleted`): Emitted when a knowledge document is soft-deleted.
- **Incident Lifecycle Consumption**: `KafkaHistoricalIncidentConsumer` consumes `incidents.resolved` (`INCIDENT_RESOLVED`) to queue `HISTORICAL_INCIDENT` indexing when `auto_index_incidents` is enabled, `incidents.updated` (`INCIDENT_REOPENED`) to mark derived historical knowledge `STALE`, and `incidents.updated` (`INCIDENT_MERGED`) to refresh impacted references.

## 2. RAG Security & Threat Mitigations
1. **Cross-Tenant Data Isolation**: Every repository, vector (`pgvector`), and keyword (`TSVECTOR`) SQL query filters by `project_id = ?`, `d.deleted_at IS NULL`, and `c.document_version_id = d.active_version_id`. `KnowledgeController` enforces `ProjectPermission` before returning data.
2. **Untrusted File Parser Hardening (`SafeDocumentParserAdapter`)**: Bounded upload sizes, ZIP entry count/uncompressed-size ratio guards (Zip-bomb prevention), Zip-Slip canonical path validation, and hardened `XMLConstants.FEATURE_SECURE_PROCESSING` / XXE DTD blocking for OOXML DOCX parsing.
3. **Indirect Prompt Injection & Secret Redaction (`DocumentSanitizer`)**: Strips control/role injection delimiters (`<system>`, `IGNORE PREVIOUS INSTRUCTIONS`, etc.) and redacts secrets (`sk-proj-*`, Bearer tokens, DB URLs, passwords) at both ingestion write time and retrieval excerpt time.
4. **Embedding Model Compatibility**: Query vectors are filtered on `(embedding_model_key, embedding_dimension)` to prevent corrupt cosine math across dimension or model changes.
