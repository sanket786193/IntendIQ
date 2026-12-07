# Local Ollama Setup Guide

## Running Ollama Locally

1. Install Ollama locally or start a local container on port `11434`.
2. Pull a structured-JSON-capable model (default configured in `application.yml`):
   ```powershell
   ollama pull llama3.1:8b
   ```
3. Configure IncidentIQ environment variables:
   ```powershell
   $env:INCIDENTIQ_AI_ENABLED = "true"
   $env:INCIDENTIQ_AI_DEFAULT_PROVIDER = "OLLAMA"
   $env:OLLAMA_BASE_URL = "http://localhost:11434"
   $env:INCIDENTIQ_AI_OLLAMA_MODEL = "llama3.1:8b"
   ```

Ollama inference records token usage counts when returned by Ollama (`PROVIDER_REPORTED`) or marks usage unavailable if omitted, and always records `estimatedCost = 0.000000` USD.
