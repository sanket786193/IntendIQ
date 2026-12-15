# Phase 13 — Independent Test Execution & Coverage Report

- **Verification Date**: 2026-12-10
- **Environment**: Windows, JDK `24.0.2` (`--release 21`), Node `v22.16.0`, npm `11.4.1`, Docker Desktop offline (`dockerDesktopLinuxEngine` unavailable)

---

## 1. Executed Test Suites (Post-Remediation)

| Suite / Command | Scope Covered | Executed | Passed | Failed | Skipped | Status |
|---|---|---:|---:|---:|---:|---|
| `.\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"` | All non-Docker Java unit, domain, service, `@WebMvcTest` security slice, AI/RAG deterministic evaluation, OpenAPI export & ArchUnit suites (`46` Surefire suites) | `175` | `175` | `0` | `0` | **PASS** |
| Included in above: `ArchitectureFitnessTest` | Hexagonal boundaries, module cycles, controller/consumer port usage, constructor DI | `35` | `35` | `0` | `0` | **PASS** |
| Included in above: Phase 13 Regression Tests | `RagKeywordEscapingTest` (`1`), `JdbcLogSearchAdapterServiceNameTest` (`1`) | `2` | `2` | `0` | `0` | **PASS** |
| `maven-failsafe-plugin` (`*IntegrationTest`, `*ApplicationTests`) | `11` Testcontainers integration test classes + `IncidentIqApplicationTests` (`Postgres`+`pgvector`, `Kafka`, `Redis`, Mailpit) | `0` | `0` | `0` | `12 classes` (`-DskipITs`) | **BLOCKED** (Docker offline) |
| `npm run lint` (`tsc --noEmit -p tsconfig.app.json`) | TypeScript strict type checking (`frontend/src`) | — | — | `0` | — | **PASS** |
| `npm test` (`vitest run`) | `src/test/app.test.tsx` (Auth, Single-Flight Refresh, SSE Bearer Header, Simulation/Resolve DTOs, 404 Route, Reopened Filter) | `8` | `8` | `0` | `0` | **PASS** |
| `npm run build` (`vite build`) | Production static bundle (`dist/`, zero >500 kB chunk warnings) | — | — | `0` | — | **PASS** |
| `npm run test:e2e` (`playwright test`) | Full browser E2E (`frontend/e2e/incidentiq.spec.ts`) | `0` | `0` | — | — | **BROKEN / BLOCKED** (`@playwright/test` absent + Docker offline) |
| `docker compose config --quiet` (`compose.yml` & `compose.prod.yml`) | Compose YAML interpolation & schema check with `.env.example` | `2` | `2` | `0` | `0` | **PASS** |
| `bash -n` on `incidentiq/scripts/**/*.sh` | Shell syntax validation across backup, deployment & demo scripts | `13` | `13` | `0` | `0` | **PASS** |

- **Executed Test Pass Rate**: `183 / (183 + 0) = 100.0%` (`12` Docker-dependent IT classes skipped cleanly via `-DskipITs`; `test:e2e` unrunnable).

---

## 2. Actual JaCoCo `0.8.13` Code Coverage (Non-Docker Run, `955` Classes)

| Counter / Hexagonal Layer | Covered | Total | Percentage | Notes |
|---|---:|---:|---:|---|
| **Overall Instruction** | `52,000` | `106,695` | `48.74%` | Lowered by `-DskipITs` skipping JDBC/Kafka/Redis IT suites |
| **Overall Branch** | `2,575` | `7,200` | `35.76%` | — |
| **Overall Line** | `10,482` | `21,303` | **`49.2%`** | Expected to rise materially once Testcontainers ITs execute |
| **Overall Complexity** | `2,470` | `7,967` | `31%` | — |
| **Overall Method** | `1,970` | `4,321` | `45.59%` | — |
| **Overall Class** | `641` | `955` | `67.12%` | — |
| `domain` layer (`LINE`) | `2,861` | `3,738` | **`76.54%`** | Core domain aggregates, state machines & policies |
| `cross-cutting` (`LINE`) | `617` | `829` | **`74.43%`** | `security`, `reliability`, `monitoring`, `common`, `config` |
| `application` layer (`LINE`) | `4,275` | `6,883` | **`62.11%`** | Use case services & coordinators |
| `infrastructure` layer (`LINE`) | `2,729` | `9,853` | **`27.7%`** | JDBC, Kafka, Redis, pgvector & HTTP adapters tested by blocked ITs |
