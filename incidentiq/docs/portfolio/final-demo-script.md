# IncidentIQ — 5–7 Minute Technical Demonstration Script

## 0:00 – 0:45 | Problem Framing & Landing Page (`/`)
- Open `/` (**Landing Page**): highlight the problem (log volume, duplicate alert storms, split-brain Kafka bugs, ungrounded AI wrappers).
- Walk through the 8-stage pipeline diagram (`Application Logs -> Outbox -> Kafka -> Sliding-Window Detection -> AI & pgvector RAG -> SSE -> Resolution`) and switch real product captures in the Hero preview.
- Click **Explore Live Demo** (`/demo`).

## 0:45 – 2:00 | Isolated Demo Sandbox & Services (`/demo`)
- Point out the top banner: explicitly isolated `Commerce Platform` tenant (`demo_<id>`), synthetic telemetry badge, external alert suppression (`SMTP/Webhook disabled`), and strict rate/AI quota counters.
- Review the 5 pre-seeded services (`Payment Service`, `Order Service`, `Inventory Service`, `Authentication Service`, `Notification Service`) on the Overview tab.
- Switch briefly to **Logs** to show normalized JSON attributes and trace IDs.

## 2:00 – 3:30 | Controlled Failure Simulation & Automatic Detection
- Click **Scenario A: DB Connection Exhaustion**.
- Point to the live **7-Stage Simulation Trace** showing log generation, SHA-256 normalization, outbox TX, Kafka dispatch, sliding-window match (`ERROR_COUNT >= 3 in 60s`), `OPEN` incident creation, and suppressed external alert.
- Switch to **Detection Rules** to explain deterministic fingerprinting and cooldowns.

## 3:30 – 5:00 | Incident Investigation, Grounded AI RCA & RAG
- Open **Incidents & AI RCA**, select the new `CRITICAL` synthetic incident, and click **Acknowledge**.
- Click **Run Deterministic AI RCA** (note explicit `DETERMINISTIC_DEMONSTRATION` mode badge & decremented session quota).
- Click **`Cite [E1]`** to open the **Evidence Drawer** showing grounded synthetic telemetry rather than opaque LLM prose.
- Open **Knowledge Base**, search `HikariPool`, and explain how live PostgreSQL runs `pgvector` cosine similarity + GIN `tsvector` Reciprocal Rank Fusion (`RRF`).

## 5:00 – 6:30 | Resolution, Analytics & Engineering Quality Gates
- Return to **Incidents & AI RCA**, enter a resolution summary, click **Resolve Incident**, and verify **Overview** active/resolved counters update cleanly.
- Open `/docs/log-ingestion` to show copyable SDK integration snippets (Java `RestClient`, Go, Python, Node.js, cURL) using `INCIDENTIQ_INGEST_KEY` placeholders.
- Summarize verification (`ArchUnit 35/35`, Maven Surefire unit/slice tests, Vitest, Vite code-split bundle, fail-fast `ProductionConfigurationValidator`, and Nginx TLS/SSE proxy).

## Offline / Provider-Unavailable Fallback Note
- If Docker Desktop or OpenAI/Ollama credentials are unavailable during an interview, `/demo` runs cleanly in `DETERMINISTIC_BROWSER_SANDBOX` mode without fabricating live LLM accuracy claims.
