# Incident Lifecycle End-to-End Local Demo (Phase 07)

Follow these 12 steps against a running local IncidentIQ (`dev` profile with `docker compose up -d`):

1. **Generate 6 database timeout logs** for Payment Service:
   ```powershell
   java examples/log-generator/LogGenerator.java --mode=phase7-demo
   ```
2. **Verify HIGH detection candidate** created (`GET /api/v1/projects/$PROJECT_ID/detections`).
3. **Verify 1 `OPEN` incident** created automatically (`GET /api/v1/projects/$PROJECT_ID/incidents?status=OPEN`).
4. **Acknowledge**: `POST /api/v1/projects/$PROJECT_ID/incidents/$INCIDENT_ID/acknowledge`
5. **Assign**: `POST /api/v1/projects/$PROJECT_ID/incidents/$INCIDENT_ID/assign` (`{"assigneeUserId":"<user-uuid>","reason":"Database SRE"}`)
6. **Investigate & Attach Evidence**:
   - `POST /incidents/$INCIDENT_ID/investigate`
   - `POST /incidents/$INCIDENT_ID/evidence` (`{"evidenceType":"LOG_EVENT","sourceResourceId":"<log-uuid>"}`)
7. **Add Investigation Note**: `POST /incidents/$INCIDENT_ID/comments`
8. **Mitigate**: `POST /incidents/$INCIDENT_ID/mitigate`
9. **Resolve**: `POST /incidents/$INCIDENT_ID/resolve`
10. **Statistics (MTTA / MTTR)**: `GET /api/v1/projects/$PROJECT_ID/incidents/statistics`
11. **Reopen**: `POST /incidents/$INCIDENT_ID/reopen` (`{"reason":"Database timeout recurred"}`) — verifies Cycle #2 opens without losing Resolution #1.
12. **Complete Timeline**: `GET /api/v1/projects/$PROJECT_ID/incidents/$INCIDENT_ID/timeline`

Import [incidentiq-incidents.postman_collection.json](../api/incidentiq-incidents.postman_collection.json) into Postman for ready-to-run parameterized requests.
