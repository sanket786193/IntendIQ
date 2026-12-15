# End-to-End & Automated Verification Results

- **Audit Commit Base**: `480e536` (with full-stack audit fixes applied)
- **Verification Timestamp**: 2026-12-15
- **Scope**: Complete post-fix execution of backend unit/slice/security/architecture suites (`Surefire`), OpenAPI/packaging/JaCoCo verification, and frontend TypeScript, Vitest, and Vite production build checks; plus exact documentation of container-blocked E2E & integration suites.

---

## 1. Executed & Verified Suites (Post-Fix)

| Suite / Command | Scope Covered | Result | Exact Metrics |
|---|---|---|---|
| **Backend `.\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"`** | Main compilation (`--release 21`), `47` Surefire suites (unit, domain, WebSecurity `@WebMvcTest` slices, `ArchitectureFitnessTest`, `OpenApiSpecExportTest`), Spring Boot executable JAR repackaging, JaCoCo coverage report | **PASS (`BUILD SUCCESS`, `02:41 min`)** | `1,045` main Java files, `64` test Java files, **`178 / 178` tests passed** (`0` failures, `0` errors, `0` skipped), **`35 / 35` ArchUnit rules**, **`955` JaCoCo classes analyzed** |
| **Frontend `npm run typecheck`** | `tsc --noEmit -p tsconfig.app.json` (React 18, strict TS, Vite routes, types) | **PASS (`0` errors)** | Zero TypeScript errors across app, features, pages, and tests |
| **Frontend `npm test` (`vitest run`)** | Auth token single-flight refresh (`workflows.test.tsx`), login/navigation/role guards (`app.test.tsx`), enterprise workflows (`ui-workflows.test.tsx`), plus RFC 9457 `errors` & `LogExplorerPage` URL persistence regression tests | **PASS** | **`26 / 26` tests passed** across **`3` test files** (`workflows.test.tsx` `8/8`, `app.test.tsx` `8/8`, `ui-workflows.test.tsx` `10/10`) |
| **Frontend `npm run build` (`vite build`)** | Production tree-shaking & code-split bundles | **PASS (`15.74s`)** | **`2,113` modules**; entry JS `66.74 kB` (`17.91 kB` gzip), CSS `29.83 kB` (`6.48 kB` gzip), lazy `charts-vendor` `407.28 kB` (`111.43 kB` gzip) |

---

## 2. Backend JaCoCo Measurement (Unit & Slice Execution Only)

From `target/site/jacoco/jacoco.csv` after clean build (`-DskipITs`, so `12` `*IntegrationTest` / `ApplicationTests` classes did not execute):

| Metric | Covered | Missed | Total | Ratio |
|---|---|---|---|---|
| **Instructions** | `52,091` | `54,646` | `106,737` | `48.80%` |
| **Lines** | `10,506` | `10,813` | `21,319` | `49.28%` |
| **Branches** | `2,576` | `4,624` | `7,200` | `35.78%` |

*(Low branch/line ratio in infrastructure persistence adapters directly reflects `12` PostgreSQL/Kafka/Redis Testcontainers integration test classes being skipped via `-DskipITs` while Docker Desktop is offline.)*

---

## 3. Infrastructure-Blocked Suites (`BLOCKED`)

| Suite / Spec | Requirement | Blocker |
|---|---|---|
| **Maven Failsafe (`11` `*IntegrationTest.java` + `IncidentIqApplicationTests.java`)** | `pgvector/pgvector:pg16`, `apache/kafka:3.8.1`, `redis:7.4-alpine`, local test SMTP via Testcontainers | Docker Desktop daemon unavailable offline on Windows host |
| **Playwright E2E (`frontend/e2e/incidentiq.spec.ts`)** | Live backend + Compose DB/Kafka/Redis + frontend server (`connect, detect, read notification, resolve and verify dashboard`) | Blocked by offline Docker daemon |
| **k6 Load & Soak Suite (`performance/k6/*.js`)** | Running full stack + `k6` CLI | `k6` not installed and Docker daemon offline |
| **Live AI / Embedding Evaluation (`OPENAI` / `OLLAMA`)** | Network/API key or local Ollama runtime | Offline sandbox without paid LLM credentials |
