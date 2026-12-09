# Phase 09 — RAG Evaluation Results

## Executed Verification Scope
- **Command**: `mvnw.cmd test -o -B -Dtest=ArchitectureFitnessTest,RagDomainChunkingAndRankingTest,RagUseCasesAndEvaluationTest,RagWebSecuritySliceTest,Analysis*`
- **Observed Result**: `50/50` tests passed (`Failures: 0, Errors: 0, Skipped: 0`) across `RagDomainChunkingAndRankingTest` (7), `RagUseCasesAndEvaluationTest` (2), `RagWebSecuritySliceTest` (1), `ArchitectureFitnessTest` (28), `AnalysisDomainAndValidationTest` (7), `AnalysisUseCasesAndEvaluationTest` (4), and `AnalysisWebSecuritySliceTest` (1).
- **Important Caveat**: `RagUseCasesAndEvaluationTest` exercises the 20-scenario corpus (`src/test/resources/rag-evaluation/scenarios.json`) using deterministic feature-hashing test embeddings (`DeterministicEmbeddingTestAdapter`) and an in-memory repository stub; live PostgreSQL `pgvector/pg16` + Kafka execution (`RagPgvectorKafkaIntegrationTest`) and live external OpenAI/Ollama embedding APIs require Docker and API credentials respectively (`BLOCKED` in offline sandbox without Docker daemon).

## Thresholds Enforced by Automated Suite
- Positive corpus recall@5 (`HYBRID`): asserted `>= 0.85` (beating `NO_RAG` baseline of `0.0`).
- Positive corpus MRR (`HYBRID`): asserted `> 0.75`.
- Project isolation & deletion exclusion: asserted `0` cross-project (`Project B`) or deleted chunks across all 20 scenarios.
- Negative/off-topic scenarios: asserted empty keyword matches for unrelated terms/deleted artifacts.
- Indirect prompt injection sanitization: asserted `<system>` tags stripped from retrieved excerpts.
- Graceful degradation: asserted automatic `KEYWORD` fallback when embedding provider fails during `HYBRID` retrieval.
