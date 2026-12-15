# IncidentIQ Interactive Demo Environment Specification

## 1. Dual-Mode Architecture
1. **Connected Opt-In Backend Mode (`incidentiq.demo.enabled=true`)**:
   - Exposed under `/api/v1/demo/**` (`DemoController.java`) only when explicitly enabled (enabled in `application-dev.yml`, disabled by default in `application.yml` and `application-prod.yml`).
   - Stores isolated synthetic `Commerce Platform` sessions inside `InMemoryDemoSessionRepository` keyed by unguessable random `X-IncidentIQ-Demo-Token` SHA-256 hashes.
2. **Deterministic Browser Sandbox Fallback**:
   - When the static frontend loads without a running backend (e.g., portfolio static hosting), `/demo` seamlessly initializes an isolated browser-memory `Commerce Platform` session explicitly labeled **`DETERMINISTIC_BROWSER_SANDBOX`**.

## 2. Seeded Dataset (`Commerce Platform`)
- **Services**: `Payment Service`, `Order Service`, `Inventory Service`, `Authentication Service`, `Notification Service`.
- **Pre-Seeded Data**: Baseline healthy logs, `4` active detection rules, `1` historical resolved `HikariPool-1` incident (`DEMO-0001`), and `3` synthetic runbook/postmortem documents.
- **Reproducible CLI Scripts (`scripts/demo/`)**: `seed-demo-data.sh`, `generate-normal-traffic.sh`, `generate-incident.sh`, `run-end-to-end-demo.sh`, `reset-demo-data.sh`. Fixed batch payload contract (`"logs"` instead of `"events"`) during Phase F5.
