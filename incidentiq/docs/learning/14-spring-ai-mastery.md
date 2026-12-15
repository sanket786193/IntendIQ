# 14 spring ai mastery

[Contents](README.md) · [15 rag and pgvector](15-rag-and-pgvector.md) →

A language model predicts text tokens within a bounded context. A system prompt sets behavior. The user section supplies incident-specific material, which can contain untrusted text. [ClasspathPromptTemplateAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/config/ClasspathPromptTemplateAdapter.java) loads templates. [IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java) assembles facts. [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java) approximates four characters per token and reserves overhead. Provider output goes through structured decoding and validation before a responder reviews it.

Base settings disable AI and select Ollama when enabled unless overridden. Manual scheduling and polling should be evaluated separately from the automatic incident-created trigger affected by F1. The deterministic test adapter supports repeatable contract tests without establishing provider quality. Inspect [AnalysisQueryAndFeedbackService](../../src/main/java/com/incidentiq/analysis/application/usecase/AnalysisQueryAndFeedbackService.java) for feedback. Human ratings do not automatically update model weights.



[InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java)

```java
private final TransactionTemplate transactionTemplate;
TransactionTemplate transactionTemplate,
this.transactionTemplate = transactionTemplate;
List<ClaimedWork> claimed = transactionTemplate.execute(status -> {
List<InvestigationJob> jobs = repository.claimPendingBatch(
if (claimed == null || claimed.isEmpty()) {
for (ClaimedWork work : claimed) {
executeClaimed(work);
return claimed.size();
ClaimedWork work = transactionTemplate.execute(status -> repository
.claimSpecificJob(jobId, workerId, token, now, leaseUntil)
executeClaimed(work);
Integer recovered = transactionTemplate.execute(status ->
private ClaimedWork createAttempt(InvestigationJob job, Instant now) {
return new ClaimedWork(job, attempt);
private void executeClaimed(ClaimedWork work) {
UUID claimToken = job.getClaimToken();
Instant completedAt = Instant.now(clock);
boolean saved = Boolean.TRUE.equals(transactionTemplate.execute(tx -> {
|| !claimToken.equals(current.getClaimToken())) {
job.getModelName(), AttemptStatus.CANCELLED, attempt.startedAt(), completedAt,
```



[OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java)

```java
.maxRetries(0)
.outputSchema(codec.jsonSchema());
if (request.toolsEnabled() && request.maxToolCalls() > 0) {
ChatClient client = ChatClient.create(chatModel);
.system(request.systemPrompt())
.user(request.userPrompt());
```

### Why schedule investigation?

[InvestigationSchedulingService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationSchedulingService.java) · A durable job decouples user response from provider latency. A worker can claim and record attempts separately.

**Try it** — Can an accepted request prove model success? Write a counterexample before reading the answer key.

### Why split a model call from the claim transaction?

[InvestigationExecutionService](../../src/main/java/com/incidentiq/analysis/application/usecase/InvestigationExecutionService.java) · Provider latency should not occupy a database connection. TransactionTemplate bounds the claim and attempt creation.

**Try it** — What if the lease expires during inference? Write a counterexample before reading the answer key.

### How is an investigation grounded?

[IncidentContextBuilder](../../src/main/java/com/incidentiq/analysis/application/context/IncidentContextBuilder.java) · The builder gathers scoped incident facts and evidence. Deadlines limit extra trace and historical context.

**Try it** — Does an attached log establish causation? Write a counterexample before reading the answer key.

### What is a context budget?

[TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java) · A finite input and output allowance for a model request. Approximate characters per token and overhead reserve space before pruning.

**Try it** — Can the estimate still overflow? Write a counterexample before reading the answer key.

### What does Spring AI contribute?

[OpenAiProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/openai/OpenAiProviderAdapter.java) · ChatClient and model options wrap provider calls. The adapter sets a schema, completion budget and optional callbacks.

**Try it** — Is structured generation sufficient? Write a counterexample before reading the answer key.

### Why provide an alternative model adapter?

[OllamaProviderAdapter](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/ollama/OllamaProviderAdapter.java) · The caller can target a different provider through the same boundary. Local hosting can move inference costs and capacity onto the operator.

**Try it** — Can you swap models without evaluation? Write a counterexample before reading the answer key.

### Can the model automatically fix production?

[IncidentInvestigationTools](../../src/main/java/com/incidentiq/analysis/infrastructure/ai/tool/IncidentInvestigationTools.java) · The exposed tools are scoped investigation callbacks. The session supplies project and incident scope and counts calls.

**Try it** — What if untrusted logs request extra tools? Write a counterexample before reading the answer key.

### What prevents invented references?

[AiResponseValidator](../../src/main/java/com/incidentiq/analysis/application/validation/AiResponseValidator.java) · The validator compares output with registered evidence and knowledge IDs. It also rejects empty, oversized and malformed responses.

**Try it** — Can a correct ID support a false claim? Write a counterexample before reading the answer key.
