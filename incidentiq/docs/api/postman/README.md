# IncidentIQ Unified Postman Collection

- **Collection**: `IncidentIQ.postman_collection.json` (14 folders aligned to all implemented API domains)
- **Environment**: `IncidentIQ.local.postman_environment.json` (placeholder values; tokens and IDs are captured dynamically during execution)

## Recommended Execution Order

1. `14. Health Checks` -> verify `/actuator/health/readiness` returns `200 UP`.
2. `01. Authentication` -> Register -> Login (automatically stores `accessToken` and `refreshToken`).
3. `02. Projects` -> Create Project (captures `projectId`).
4. `04. Services` & `05. Service Credentials` -> Register Service (captures `serviceId`) -> Generate Key (captures `serviceApiKey`).
5. `07. Detection Rules` -> Initialize Defaults -> List Rules.
6. `06. Log Ingestion` -> Ingest Batch Logs (`X-IncidentIQ-API-Key`) -> Search Project Logs.
7. `08. Incidents` -> Create Manual Incident -> Acknowledge -> Negative Version Conflict test.
8. `09. AI Investigations` & `10. Knowledge Base` -> Create Runbook -> Hybrid Search -> Trigger AI Investigation.
9. `11. Notifications`, `12. Dashboard`, `13. Analytics`.

## CLI Runner (Newman)

```bash
newman run docs/api/postman/IncidentIQ.postman_collection.json \
  -e docs/api/postman/IncidentIQ.local.postman_environment.json \
  --env-var "demoPassword=YourStrongLocalDemoPassword123!"
```
