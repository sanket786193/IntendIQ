# LLM Provider Abstraction & Spring AI 2.1.0 Integration

## Port / Adapter Design

The application core communicates solely through `com.incidentiq.analysis.application.port.out.LlmProviderPort`:

- `LlmProvider.OPENAI` -> `OpenAiProviderAdapter` (`com.incidentiq.analysis.infrastructure.ai.openai`)
- `LlmProvider.OLLAMA` -> `OllamaProviderAdapter` (`com.incidentiq.analysis.infrastructure.ai.ollama`)
- `LlmProvider.TEST` -> `DeterministicTestLlmProviderAdapter` (`com.incidentiq.analysis.infrastructure.ai.test`, active only under `@Profile("test")`)

### Configuration Precedence

1. **Project override (`project_ai_settings`)**: `preferredProvider` and `preferredModel` configured via `PUT /api/v1/projects/{projectId}/ai/settings`.
2. **Global defaults (`application.yml` / `AiAnalysisProperties`)**: `incidentiq.ai.default-provider` (`OPENAI` | `OLLAMA` | `TEST`) and provider-specific model settings.

## Resilience Controls (`ProviderResilienceGuard`)

External provider calls execute outside database transactions and are protected by:

- **Per-Provider Circuit Breaker (`CLOSED` / `OPEN` / `HALF_OPEN`)**: Opens after `incidentiq.ai.resilience.circuit-breaker-failure-threshold` consecutive retryable failures and fast-fails requests for `circuit-breaker-open-duration`.
- **Semaphore Bulkhead**: Caps concurrent external LLM calls at `incidentiq.ai.jobs.max-concurrent`.
- **Bounded Timeout**: Enforces `incidentiq.ai.resilience.request-timeout` via `CompletableFuture.get(...)`.
- **Failure Classification**:
  - **Non-retryable**: `PROVIDER_AUTH_ERROR` (401/403), `UNSUPPORTED_MODEL` (404), `CONTEXT_LENGTH_EXCEEDED`.
  - **Retryable**: `PROVIDER_RATE_LIMITED` (429), `PROVIDER_TIMEOUT`, `PROVIDER_UNAVAILABLE` (502/503/504 / connection failure), `CIRCUIT_BREAKER_OPEN`, `BULKHEAD_FULL`.

## Token Usage & Cost Estimation (`CostEstimator`)

- OpenAI token counts (`inputTokens`, `outputTokens`, `totalTokens`) are extracted from Spring AI `ChatResponse` metadata when provided (`UsageSource.PROVIDER_REPORTED`) and estimated in USD using configurable per-1K pricing properties.
- Local Ollama and `TEST` provider runs record `estimatedCost = 0.000000` USD.
- Missing provider metadata is persisted honestly as `UsageSource.UNAVAILABLE` (`null` cost/token fields) rather than fabricated.
