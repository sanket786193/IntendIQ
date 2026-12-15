# Visual Regression Report

- **Existing Captured Reference Artifacts**: Historical local-stack screenshots remain preserved in `docs/frontend/overview.png`, `docs/frontend/incident.png`, and `docs/frontend/mobile-logs.png` from earlier Docker execution.
- **Current Environment Limitation (`BLOCKED`)**: Fresh post-remediation live screenshots across all 13 desktop and mobile screens (`1920px`, `1440px`, `1280px`, `1024px`, `768px`, `390px`, `375px`) could not be captured because Docker Desktop daemon is offline on this Windows host, preventing Spring Boot, PostgreSQL/pgvector, and Kafka startup for live Playwright execution (`e2e/incidentiq.spec.ts`).
- **Updated E2E Compatibility**: `frontend/e2e/incidentiq.spec.ts` selectors were updated cleanly to interact with `ConfirmDialog` buttons, `EvidenceDrawer`, and `Knowledge Base` navigation rather than removed native browser `confirm()` dialogs.
