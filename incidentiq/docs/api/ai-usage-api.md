# Project AI Configuration & Usage API (`ProjectAiController`)

Base path: `/api/v1/projects/{projectId}/ai`

## Get Project AI Settings

`GET /api/v1/projects/{projectId}/ai/settings` (`VIEW_INCIDENTS`)

Returns effective project settings (`ProjectAiSettingsResponse`), falling back to global system defaults if no project-specific row exists in `project_ai_settings`.

## Update Project AI Settings

`PUT /api/v1/projects/{projectId}/ai/settings` (`CONFIGURE_AI` — `OWNER`, `MAINTAINER`)

Request body (partial fields supported; unspecified fields retain current settings):
```json
{
  "aiEnabled": true,
  "autoAnalysisEnabled": true,
  "eligibleSeverities": ["HIGH", "CRITICAL"],
  "preferredProvider": "OPENAI",
  "preferredModel": "gpt-4.1-mini",
  "monthlyTokenBudget": 1000000,
  "maxJobsPerDay": 200
}
```

Validation bounds: `monthlyTokenBudget >= 1000` (when set), `maxJobsPerDay` in `1..5000`, `preferredProvider` in `OPENAI` | `OLLAMA` | `TEST`. Enforces project archival check (`409 Conflict` when archived).

## Query Project AI Token Usage & Estimated Cost

`GET /api/v1/projects/{projectId}/ai/usage?from=<ISO>&to=<ISO>` (`VIEW_AI_USAGE` — `OWNER`, `MAINTAINER`)

Defaults to the trailing 30 days when `from`/`to` are omitted. Returns `ProjectAiUsageResponse` (`totalJobs`, `completedJobs`, `failedJobs`, `totalAttempts`, `totalInputTokens`, `totalOutputTokens`, `totalTokens`, `totalEstimatedCostUsd`, `currency`, `tokensByProvider`).
