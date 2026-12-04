# Log Ingestion Test Plan (Phase 04)

## 1. Test Pyramid Coverage

| Suite | Scope | Dependencies | Execution Mode |
|---|---|---|---|
| `LogValidationNormalizationSanitizationTest` | Domain chain validators, `WARNING->WARN` normalization, reserved attribute stripping, ReDoS-safe sanitization, deterministic SHA-256 fingerprinting | Pure JVM (JUnit 5 + AssertJ) | Non-Docker unit test |
| `LogIngestionAndQueryServiceTest` | Single & batch ingestion, partial acceptance, deduplication/conflict handling, `InMemoryIngestionRateLimiter`, `LogCursorCodec`, `LogQueryService`, `LogRetentionService`, Micrometer metrics | Mockito + `SimpleMeterRegistry` + fixed `Clock` | Non-Docker unit test |
| `IngestionWebSecuritySliceTest` | `@Order(1)` vs `@Order(2)` filter chain isolation, API key failures & metric, `413` pre-Jackson payload guard, `201/200/409/429` status mapping, JWT query RBAC (`200/403/404`) | `@WebMvcTest` + MockMvc | Non-Docker slice test |
| `ArchitectureFitnessTest` | Module boundaries (`ingestion`, `security`, `service`, `project`) & zero cycles | ArchUnit JUnit 5 | Non-Docker unit test |
| `LogIngestionPostgresIntegrationTest` | Flyway `V1`–`V4`, JDBC `ON CONFLICT`, DB JSONB sanitization, concurrent retry race, lifecycle blocks, cursor pagination, retention cleanup | `@SpringBootTest` + Testcontainers `postgres:16-alpine` | Requires running Docker daemon |

## 2. Verification Commands

```powershell
# Non-Docker suite (unit, slice, ArchUnit)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-24"
.\mvnw.cmd test -B "-Dtest=!*IntegrationTest,!*ApplicationTests"

# Full integration suite (requires Docker Engine running)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-24"
.\mvnw.cmd test -B
```
