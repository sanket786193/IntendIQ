# Runbook: AI Investigation / Embedding Provider Failure

## Detection Signals
- Alert: `IncidentIqCircuitBreakerOpen` (`incidentiq_circuitbreaker_state{breaker=~"llm:.*|embedding:.*"} >= 2`)
- Logs: `Circuit breaker transition breaker=llm:... to=OPEN`

## Behavior & Recovery
1. `ProviderResilienceGuard` and `EmbeddingResilienceGuard` automatically trip OPEN at >=50% failure rate across the sliding window, short-circuiting provider calls for `openWaitDuration` (default 60s) before admitting up to 2 `HALF_OPEN` probes.
2. AI investigation & RAG indexing jobs transition gracefully with retryable backoff without blocking incident ingestion or PostgreSQL locks.
3. Check upstream OpenAI/Ollama health and API key validity (`OPENAI_BASE_URL`, `OLLAMA_BASE_URL`).
4. Never bypass `FAIL_CLOSED` distributed rate limits while provider outage is ongoing.
