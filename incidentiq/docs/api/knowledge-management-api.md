# Knowledge Base, Search & Indexing API

All endpoints are project-scoped under `/api/v1/projects/{projectId}/knowledge` and require Bearer JWT authentication plus project RBAC permissions:

| Endpoint | Method | Permission | Purpose |
|---|---|---|---|
| `/documents` | `POST` | `MANAGE_KNOWLEDGE` | Create text/markdown knowledge document (content SHA-256 deduplicated) |
| `/documents/upload` | `POST` | `MANAGE_KNOWLEDGE` | Multipart upload (`TXT`, `MD`, `PDF`, `DOCX`) with parser safety limits |
| `/documents` | `GET` | `VIEW_KNOWLEDGE` | Paginated list (`documentType`, `status`, `page`, `size`) |
| `/documents/{documentId}` | `GET` | `VIEW_KNOWLEDGE` | Fetch document metadata and active revision status |
| `/documents/{documentId}` | `PATCH` | `MANAGE_KNOWLEDGE` | Update metadata/content (responders limited to own documents; verify restricted to Owner/Maintainer) |
| `/documents/{documentId}` | `DELETE` | `DELETE_KNOWLEDGE` | Soft-delete document and exclude from retrieval |
| `/documents/{documentId}/versions` | `GET` | `VIEW_KNOWLEDGE` | List indexing revisions |
| `/documents/{documentId}/chunks` | `GET` | `VIEW_KNOWLEDGE` | Paginated active version chunks |
| `/documents/{documentId}/reindex` | `POST` | `REINDEX_KNOWLEDGE` | Queue a new indexing revision |
| `/documents/{documentId}/verify` | `POST` | `VERIFY_KNOWLEDGE` | Set verification status (`VERIFIED`, `STALE`, `REJECTED`, `UNVERIFIED`) |
| `/indexing-jobs` | `GET` | `VIEW_KNOWLEDGE` | Paginated indexing jobs (optional `documentId`) |
| `/indexing-jobs/{jobId}` | `GET` | `VIEW_KNOWLEDGE` | Get indexing job details |
| `/indexing-jobs/{jobId}/retry` | `POST` | `REINDEX_KNOWLEDGE` | Retry a `FAILED` or `CANCELLED` indexing job |
| `/indexing-jobs/{jobId}/cancel` | `POST` | `REINDEX_KNOWLEDGE` | Cooperatively cancel a queued/running indexing job |
| `/search` | `POST` | `VIEW_KNOWLEDGE` | Execute `SEMANTIC`, `KEYWORD`, or `HYBRID` (RRF) search |
| `/statistics` | `GET` | `VIEW_KNOWLEDGE` | Document, indexing, cache, and embedding usage summary |
| `/settings` | `GET` / `PUT` | `VIEW_KNOWLEDGE` / `CONFIGURE_RAG` | Read or update `project_rag_settings` |

Postman collection: [incidentiq-rag.postman_collection.json](file:///C:/Second-Project/incidentiq/incidentiq/docs/api/incidentiq-rag.postman_collection.json)
