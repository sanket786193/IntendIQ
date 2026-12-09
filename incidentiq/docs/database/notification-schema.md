# Phase 10 Database & Messaging Schema (`V10__init_notification_schema.sql`)

Migration file: [V10__init_notification_schema.sql](file:///C:/Second-Project/incidentiq/incidentiq/src/main/resources/db/migration/V10__init_notification_schema.sql)

## Tables Added
- **`notifications`**: Per-recipient inbox rows with `(project_id, recipient_user_id, source_event_id, event_type)` uniqueness, `read_status` (`UNREAD`/`READ`), `action_url`, and `payload` JSONB.
- **`notification_preferences`**: Global (`project_id IS NULL`) and project-override channel, event type, minimum severity, timezone, quiet-hours (`HH:mm`), and `critical_bypass_quiet_hours` settings.
- **`project_notification_integrations`**: Project `SLACK` / `WEBHOOK` destinations with AES-256-GCM encrypted `target_url` and `signing_secret_cipher` (`AesSecretCipherAdapter`).
- **`notification_deliveries`** & **`notification_delivery_attempts`**: Idempotent (`idempotency_key UNIQUE`), lease-based outbound delivery queue (`PENDING`, `PROCESSING`, `RETRY_SCHEDULED`, `SENT`, `FAILED`, `SUPPRESSED`, `DEAD_LETTER`) and per-attempt audit history.

## Notification Outbox Topics
- `incidentiq.notifications.requested.v1` (+ `.DLT`)
- `incidentiq.notifications.completed.v1`
- `incidentiq.notifications.failed.v1`
