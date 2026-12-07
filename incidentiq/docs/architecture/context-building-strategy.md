# Bounded Context Building & Token Budget Strategy

`IncidentContextBuilder`, `ContextEvidenceSelector`, and `TokenBudgetManager` construct a deterministic, sanitized, token-bounded `InvestigationContext` before any LLM call runs.

## Evidence Prioritization (`ContextEvidenceSelector`)

Evidence items receive sequential deterministic identifiers (`E1`, `E2`, ..., `En`) in strict priority order:

1. `DETECTION_RESULT`: Primary detection rule snapshot (rule type, observed metric, threshold, window, detection reason).
2. Explicitly attached incident evidence (`incident_evidence`), preserving log references even after raw log retention windows expire.
3. Priority-ranked incident logs (`FATAL` -> `ERROR` -> `HTTP 5xx` -> slow calls `>= 1000ms` -> `WARN` -> `INFO`), grouped and compressed by normalized message templates (`UUID` -> `<uuid>`, multi-digit numbers -> `<num>`) with occurrence counts and first/last timestamps.

## Token Budgeting & Truncation (`TokenBudgetManager`)

- Estimates prompt size (`~4 chars/token`) plus reserved overhead (`650` system/schema tokens + `400` tool-definition tokens when tools are enabled).
- Drops lowest-priority sections deterministically while preserving critical `E1..E5` evidence identifiers:
  1. Excess timeline facts (keeping at least 5)
  2. Excess human notes (keeping at least 3)
  3. Excess compressed log groups (keeping at least 3)
  4. Excess trailing evidence items (keeping at least 5)
- Sets `context.truncated = true` and `omittedEventCount` whenever items are pruned, and computes a SHA-256 `contextHash` over key incident & evidence fields.

## Verified Facts vs. Unverified Human Hypotheses

`InvestigationContext` explicitly separates verified telemetry (`detection`, `logGroups`, `evidenceRegistry`, `timelineFacts`) from `humanInvestigationSummary`, `humanSuspectedCause`, and `humanNotes`, ensuring prompts treat responder notes as hypotheses rather than verified proof.
