# Runbook: Embedding Provider Outage

## Detection Signals
- Alert: `IncidentIqCircuitBreakerOpen` (`breaker=~"embedding:.*"`)
- Elevated `incidentiq_rag_embedding_failures_total`.

## Behavior & Recovery
1. `EmbeddingResilienceGuard` isolates external embedding calls in a bounded bulkhead and opens circuit after sliding-window failure threshold.
2. Core incident detection, log ingestion, and keyword-based search continue functioning normally (`HYBRID` RAG falls back gracefully).
3. Queued `knowledge_indexing_jobs` retry with exponential backoff up to `max-attempts`.
4. Verify Ollama (`OLLAMA_BASE_URL`) or OpenAI (`OPENAI_BASE_URL`, `OPENAI_API_KEY`) health before resetting/retrying failed jobs.
