# AI Analysis Troubleshooting Guide

## Common Failure Codes & Diagnostics

| Failure Code / Symptom | Root Cause | Resolution |
| --- | --- | --- |
| `PROVIDER_AUTH_ERROR` | Missing or invalid `OPENAI_API_KEY` | Verify `OPENAI_API_KEY` environment variable; trigger `POST /analyses/jobs/{jobId}/retry`. |
| `UNSUPPORTED_MODEL` | Configured model does not exist in OpenAI or wasn't pulled in Ollama | Check `preferredModel` / `INCIDENTIQ_AI_OLLAMA_MODEL` and run `ollama list`. |
| `CIRCUIT_BREAKER_OPEN` | Consecutive retryable timeouts/5xx errors reached threshold | Wait for `circuit-breaker-open-duration` (default 60s); jobs automatically reschedule via `RETRY_SCHEDULED`. |
| `LEASE_EXPIRED` / `LEASE_EXPIRED_MAX_ATTEMPTS` | Worker crashed or restarted while `RUNNING` | `BoundedInvestigationWorkerScheduler.recoverExpiredLeases()` recovers stuck jobs automatically. |
| `INVALID_AI_RESPONSE` | Model output failed schema, cited nonexistent `E*` IDs, or violated safety rules even after 1 repair pass | Inspect `investigation_attempts.sanitized_error_summary` and `ai-evaluation/scenarios.json`. |
| Manual `POST /analyses` returns `400` / budget error | Daily `maxJobsPerDay` or `monthlyTokenBudget` reached, or project AI disabled | Inspect `GET /ai/settings` and `GET /ai/usage`. |
