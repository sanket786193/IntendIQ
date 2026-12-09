# OpenAI Provider Setup Guide

## Environment Configuration

Configure the following environment variables (see `.env.example`):

```powershell
$env:INCIDENTIQ_AI_ENABLED = "true"
$env:INCIDENTIQ_AI_DEFAULT_PROVIDER = "OPENAI"
$env:OPENAI_API_KEY = "sk-..."
$env:OPENAI_BASE_URL = "https://api.openai.com"
$env:INCIDENTIQ_AI_OPENAI_MODEL = "gpt-4.1-mini"
$env:INCIDENTIQ_AI_OPENAI_INPUT_COST_PER_1K = "0.000400"
$env:INCIDENTIQ_AI_OPENAI_OUTPUT_COST_PER_1K = "0.001600"
```

Alternatively, switch a single project to OpenAI using `PUT /api/v1/projects/{projectId}/ai/settings`.

## Safety Notes
- Never commit `OPENAI_API_KEY`.
- Configure `monthlyTokenBudget` and `maxJobsPerDay` on `project_ai_settings` before enabling `autoAnalysisEnabled = true` on noisy services.
