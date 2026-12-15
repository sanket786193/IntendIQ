# Developer Documentation Portal & SDK Integration Guide

- **Routes**: `/docs`, `/docs/getting-started`, `/docs/authentication`, `/docs/log-ingestion`, `/docs/detection-rules`, `/docs/incidents`, `/docs/ai-investigations`, `/docs/knowledge-base`, `/docs/api`, `/docs/architecture`.
- **Source**: [DocsPortalPage.tsx](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/features/docs/DocsPortalPage.tsx), [docsContent.ts](file:///c:/Second-Project/incidentiq/incidentiq/frontend/src/features/docs/docsContent.ts).
- **Verified SDK Snippets (`/docs/log-ingestion`)**:
  - Copyable Single (`POST /api/v1/logs/ingest`) & Batch (`POST /api/v1/logs/ingest/batch`, `{"batchId": ..., "logs": [...]}`) examples for **Java & Spring Boot (`RestClient`)**, **Go**, **Python**, **Node.js**, and **cURL**.
  - Strictly uses environment placeholder `INCIDENTIQ_INGEST_KEY` in `X-IncidentIQ-API-Key` header (never embeds credentials).
- **In-App Feature Discovery**: Non-intrusive dismissible `<FeatureDiscoveryBanner />` integrated on Ingestion Connect, Detection Rules, and Knowledge Base pages linking straight to relevant `/docs/*` pages.
