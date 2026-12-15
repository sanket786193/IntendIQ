# 13 — Final Test Execution & Coverage Results

- **Date**: 2026-12-10
- **Environment**: Windows, JDK `24.0.2` (`--release 21`), Node `v22.16.0`, npm `11.4.1`, Docker Desktop **OFFLINE** (`//./pipe/dockerDesktopLinuxEngine` unavailable)

---

## Executed Commands & Exact Outputs

1. **Backend Full Non-Docker Clean Verify**:
   ```powershell
   Set-Location incidentiq
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-24"
   .\mvnw.cmd clean verify -o -B -DskipITs "-Daether.syncContext.named.factory=noop"
   ```
   - Compilation: `1,045` main files + `64` test files (`BUILD SUCCESS`), `incidentiq-0.0.1-SNAPSHOT.jar` repackaged.
   - **Surefire**: **`176 / 176` tests passed** across **`47` test suites** (`0` failures, `0` errors, `0` skipped — includes `35/35` ArchUnit rules, `RagKeywordEscapingTest`, `JdbcLogSearchAdapterServiceNameTest`, `ResilienceExecutorShutdownTest`, `OpenApiSpecExportTest`, `ProductionConfigurationValidatorTest`, 20+20 AI/RAG deterministic eval scenarios, and all `@WebMvcTest` security slices).
   - **Failsafe ITs**: **`12` test classes skipped** (`-DskipITs`: `11` `*IntegrationTest` Testcontainers classes + `1` `IncidentIqApplicationTests`) because Docker Desktop is offline.

2. **JaCoCo `0.8.13` Coverage (955 Classes Analyzed, Non-Docker Run)**:
   - **Overall**: Line **`49.27%`** (`10,498 / 21,309`), Branch **`35.78%`** (`2,576 / 7,200`), Instruction **`48.78%`** (`52,058 / 106,713`), Complexity **`31.06%`** (`2,476 / 7,971`), Method **`45.69%`** (`1,976 / 4,325`), Class **`67.12%`** (`641 / 955`).
   - **By Layer (`LINE`)**: `domain` **`76.54%`** (`2,861 / 3,738`), `cross-cutting` **`74.43%`** (`617 / 829`), `application` **`62.11%`** (`4,275 / 6,883`), `infrastructure` **`27.84%`** (`2,745 / 9,859`).

3. **Frontend Verification (`incidentiq/frontend`)**:
   - `npm run lint` (`tsc --noEmit -p tsconfig.app.json`): **PASS** (exit `0`).
   - `npm test` (`vitest run`): **`8 / 8` passed** in `src/test/app.test.tsx` (`0` failures, `0` skipped).
   - `npm run build` (`vite build`): **PASS** (`2,086` modules transformed, max chunk `charts-vendor` `407.27 kB`).
   - `npm run test:e2e`: **BROKEN / NOT RUN** (`@playwright/test` absent from `devDependencies` + backend/Docker offline).

4. **Static Infrastructure & Example Checks**:
   - `docker compose --env-file incidentiq\.env.example config --quiet`: **PASS** on both `compose.yml` and `compose.prod.yml` (`exit=0`).
   - `bash -n` across all `13` shell scripts in `incidentiq/scripts/{backup,deployment,demo}/*.sh`: **`13 / 13` PASS**.
   - `javac.exe -d $env:TEMP incidentiq\examples\log-generator\LogGenerator.java`: **PASS** (`exit=0`).
