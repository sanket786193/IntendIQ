# Incident Detection, Lifecycle, Collaboration & Dashboard Workflow Verification

- **Modules Verified**: `detection`, `incident`, `dashboard`, `frontend/src/pages/{DetectionRulesPage,IncidentsListPage,IncidentDetailPage,DashboardOverviewPage,AnalyticsPage}.tsx`
- **Status**: `VERIFIED_UNIT_AND_SLICE` (Detection & incident unit/slice tests pass; full PostgreSQL+Kafka integration `IncidentDetectionIntegrationTest` & `IncidentLifecyclePostgresKafkaIntegrationTest` skipped offline).

---

## 1. End-to-End Detection -> Incident -> Dashboard Lifecycle

| Workflow Stage | Implemented Backend & Frontend Contracts | Verified Integrity |
|---|---|---|
| **Detection Rules & Simulation** | `DetectionRuleController` supports `ERROR_COUNT`, `ERROR_RATE`, `LATENCY_THRESHOLD`, `CRITICAL_EVENT` + `POST /defaults`, `enable`, `disable`, `archive`, `suppress`, and non-persistent `simulate`. `RuleEditor` (`Rules.tsx`) submits signal-specific fields (`threshold` / `thresholdPercent` / `latencyThresholdMs` + `minimumViolations`). | `VERIFIED` (`DetectionAlgorithmAndFingerprintTest`, `DetectionWebSecuritySliceTest`, `workflows.test.tsx`) |
| **Sliding Window & Deduplication** | Persistent `detection_observations`, `detection_states`, `detection_candidates`, and `primary_detection_episode_id` unique constraint prevent duplicate incident creation per logical episode. `DetectionRecoveryScheduler` evaluates recovery thresholds cleanly. | `VERIFIED_CODE_AND_UNIT` (`DetectionPipelineRecoveryAndSimulationTest`) |
| **Incident Creation & Optimistic Locking** | Both automatic (`KafkaIncidentDetectedConsumer`) and manual (`POST /incidents` with `manual_idempotency_key`) incident creation verified. Lifecycle actions (`acknowledge`, `assign`, `unassign`, `investigate`, `severity`, `mitigate`, `resolve`, `reopen`) enforce `IncidentTransitionPolicy` and `expectedVersion` optimistic locking (`409 Conflict`). | `VERIFIED_CODE_AND_SLICE` (`IncidentDomainAndStateMachineTest`, `IncidentWebSecuritySliceTest`) |
| **Reopen Semantics Alignment** | Reopening `RESOLVED` incidents transitions back to `INVESTIGATING`/`OPEN` while incrementing `reopen_count` (`IncidentStatus` has `OPEN, ACKNOWLEDGED, INVESTIGATING, MITIGATED, RESOLVED, MERGED` — no `REOPENED` enum). `IncidentsListPage.tsx` uses `?reopenedOnly=true`; `api.ts` `Incident['status']` union aligned to remove unused `'REOPENED'`. | `VERIFIED` (`app.test.tsx`) |
| **Collaboration, Relationships & Postmortem** | Comments (`add`, `edit`, `redact`), log/custom evidence attachment, `RELATED_TO`/`DUPLICATE_OF` linking, parent merge, timeline pagination, and postmortem upsert (`PUT /postmortem`) all verified end-to-end against `IncidentCollaborationController`. | `VERIFIED_CODE_AND_SLICE` (`ui-workflows.test.tsx`, `IncidentUseCasesAndCollaborationTest`) |
| **Dashboard Statistics & Aggregations** | `JdbcIncidentRepositoryAdapter.computeStatistics`, `DashboardAggregationService`, and `JdbcDashboardQueryAdapter` enforce `project_id` scoping, period windows (`1H`, `24H`, `7D`, `30D`), `userId`-isolated Redis cache keys (`45s` TTL), and accurate non-zero denominators (`recurrenceRatePercent` over `total - merged`). | `VERIFIED` (`DashboardAggregationServiceTest`) |
