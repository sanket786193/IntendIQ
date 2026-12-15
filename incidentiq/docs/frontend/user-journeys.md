# User Journeys

1. **Account Onboarding & First Log Verification**:
   Register (`/register`) → Guided 8-step Onboarding (`/onboarding`) → Create project & service → Generate once-revealed `X-IncidentIQ-API-Key` → Copy Java/Go/Python/JavaScript ingestion snippet or execute live test log verification → Initialize default detection rules → Open `/projects/:projectId/overview`.
2. **Real-Time Incident Detection & AI Triage**:
   Automated rule or manual declaration creates incident → Authenticated Fetch SSE frame updates unread count badge & Overview live stream → Operator inspects `/projects/:projectId/incidents/:incidentId` → Reviews ranked AI `HypothesisCard`, opens `EvidenceDrawer` for cited log/event evidence, submits `HELPFUL`/`INCORRECT_HYPOTHESIS` calibration feedback → Acknowledges, investigates, mitigates, resolves, and saves Postmortem.
3. **Log & Root-Cause Correlation**:
   From an incident or service tab, jump directly to `/projects/:projectId/logs?serviceId=...` → Click row to inspect stack trace, logger metadata, and structured `JsonViewer` attributes → Click Trace ID to pivot across distributed service logs.
4. **Knowledge Base & Hybrid RAG Authoring**:
   Navigate to `/projects/:projectId/knowledge` → Upload TXT/MD/PDF/DOCX or author markdown runbook → Monitor indexing job progress → Open `/projects/:projectId/knowledge/:documentId` to verify document revisions & semantic chunks → Query `HYBRID` (RRF) vs `SEMANTIC` (pgvector) vs `KEYWORD` (TSVECTOR) search.
