# AI Provider, Prompt Governance & Investigation Verification

- **Modules Verified**: `analysis`, `frontend/src/features/Investigation.tsx`, `frontend/src/pages/AiInvestigationsPage.tsx`
- **Status**: `VERIFIED_DETERMINISTIC` / `BLOCKED_LIVE_PROVIDER` (All deterministic investigation pipeline, sanitization, validation, and resilience tests pass offline; live OpenAI / Ollama runtime calls cannot execute offline).

---

## 1. Investigation Job Lifecycle & Guardrails

1. **Three-Phase Durable Execution (`InvestigationExecutionService.java`)**:
   - **TX B**: Claims pending job batch with lease (`claimPendingBatch`) and inserts `InvestigationAttempt`.
   - **Non-TX External Phase**: Builds bounded context (`IncidentContextBuilder`, `ContextSanitizer`, `TokenBudgetManager`), fetches historical RAG snippets via `HistoricalContextPort`, renders `PromptTemplateService` template, executes provider (`OllamaProviderAdapter` / `OpenAiProviderAdapter` or `@Profile("test")` `DeterministicTestLlmProviderAdapter`), and validates output via 9-stage `AiResponseValidator`.
   - **TX C**: Verifies `claimToken` lease ownership, persists `InvestigationResult`, `AnalysisEvidence`, and `TokenUsage`, updates job status, and enqueues `ANALYSIS_COMPLETED` / `ANALYSIS_FAILED` in `outbox_events`.
2. **Test-Only Provider Isolation**:
   - `DeterministicTestLlmProviderAdapter` is strictly annotated `@Profile("test")`, preventing synthetic fallback responses in `dev` or `prod`.
   - `application.yml` defaults `incidentiq.ai.enabled: false` and `incidentiq.ai.tools.enabled: false`; `IncidentInvestigationTools` exposes bounded read-only project-scoped tools only when explicitly enabled.
3. **Frontend UX Separation**:
   - `HypothesisCard` & `AiInvestigationsPage` distinguish `HIGH`/`MEDIUM`/`LOW` confidence badges, observed facts, grounded evidence citations (`Citation` opens `EvidenceDrawer` safely without `dangerouslySetInnerHTML`), missing evidence, limitations, and human feedback (`POST /analyses/{id}/feedback`).

---

## 2. Live Provider Verification Gap (`BLOCKED`)

- Real OpenAI (`gpt-4o-mini`) and Ollama (`llama3.2`) API calls require network egress / local Ollama daemon + valid credentials (`OPENAI_API_KEY`). Consequently, live model latency, token billing accuracy against OpenAI APIs, and real-world qualitative RCA accuracy are `BLOCKED` and recorded as `IMPLEMENTED_UNVERIFIED` pending live environment deployment.
