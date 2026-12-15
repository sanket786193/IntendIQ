# Examiner notes · after attempts only

Score out of 100. Eight answers × 7 points (3 correct mechanism, 2 concrete source evidence, 2 limitation), two coding tasks × 15 (7 correctness, 4 edge tests, 4 complexity), 8 for a coherent architecture sketch and 6 for clear communication. ≥85 defend independently, 70–84 repeat weak topics, below 70 repeat the labs. A fabricated runtime claim earns no evidence points for that question.

## Round 1 · Java and Spring Boot

1. Q001 — The Incident class owns the acknowledgment rules and each object holds its own status. acknowledge guards repeated actions and records actor-related state. An in-memory guard cannot serialize copies. Check the database version. Avoid public status setters.
2. Q005 — A shared superclass lets related failures share handling. IncidentException inherits the base while keeping failures classifiable. Abstract classes require concrete subtypes. A single error enum would trade catch specificity for fewer types. Avoid catching every runtime error as bad input.
3. Q013 — It provides compact indexed references with amortized constant append. The claimed count allows preallocation before joining the batch. The allOf join waits for the slow branch. Bound sends and account for lease time. Avoid calling parallel work wait-free.
4. Q023 — Thread.ofVirtual builds virtual worker threads. A ThreadPoolExecutor still constrains work and CallerRunsPolicy shifts overload to the submitter. Virtual threads reduce waiting cost but leave database connections and Kafka limits finite. Avoid equating thread count with capacity.
5. Q029 — The container owns a shared time dependency. Constructor injection makes fixed-time unit tests possible. That branch bypasses the test clock. Exercise an exact expiry boundary. Avoid sleep-based expiry tests.
6. Q035 — Explicit bean factories customize producer and listener behavior. KafkaProperties supplies a base which the configuration overrides. The explicit consumer map sets false. Inspect the selected factory before trusting defaults. Avoid assuming every listener uses one factory.
7. Q041 — A proxied transactional method wraps persistence and enqueue. Participating database writes can roll back together on a runtime failure. Calling another method on this bypasses fresh proxy advice. Extract a collaborating bean for distinct propagation. Avoid claiming Kafka participates in JDBC.
8. Q044 — Concurrent outer transactions can exhaust the pool. The age threshold reduces touches. REQUIRES_NEW suspends the verification transaction. The touch can write independently of a read-only outer scope. Avoid treating readOnly as nested write permission.

Check E02 and E05 against [solutions](solutions.md).

## Round 2 · Database, security and REST

1. Q053 — Registration encodes the password before User.register. The adapter isolates the password algorithm and stored format. Authentication needs matching only. Recoverable plaintext increases exposure. Avoid logging the raw request.
2. Q059 — Rotation consumes a single-use credential under a database lock. A second exchange can see the used state and revoke the family. Throwing an authentication error must preserve defensive revocations. Verify the listed types. Avoid rolling back reuse handling.
3. Q061 — Concurrent 401s in one JS runtime can share one exchange. This reduces accidental family reuse during parallel requests. A module variable does not coordinate other contexts and sessionStorage is script-readable. Avoid claiming XSS protection from tab scope.
4. Q065 — Look up membership for the specific project and actor. Check ProjectPermission against the member role before scoped reads. Use combined object and project lookup even after membership succeeds. Avoid relying on hard-to-guess UUIDs.
5. Q069 — A pessimistic lookup serializes competing rotations. The old credential is revoked inside the change transaction. Revoked credentials fail usability checks. Plan client cutover and verify failures. Avoid assuming a grace period.
6. Q101 — Concurrent sessions must agree on the current token state. An ordinary snapshot permits two readers of the same unused state. Separate replicas lack shared monitors. Use the same database transaction for check and mutation. Avoid releasing the lock before rotation.
7. Q103 — Explicit statements control batch shape and conflict behavior. The adapter can distinguish inserted data from duplicates without managing an entity graph. Bound statement parameters, memory and lock duration. Measure before tuning. Avoid assuming larger batches always win.
8. Q109 — Event payloads vary while routing and status fields remain relational. PostgreSQL stores structured values alongside searchable columns. Index only demonstrated predicates. Extra indexes add write cost. Avoid assuming JSONB preserves byte representation.

Check E06 and E09 against [solutions](solutions.md).

## Round 3 · Kafka, Redis and distributed systems

1. Q125 — Independent groups can consume a durable log at different speeds. Detection and projection need different local effects for the same ingestion. For one low-volume consumer a job table reduces operations. Multiple replayable readers favor a broker. Avoid assuming microservices are required.
2. Q131 — The producer waits for in-sync replication acknowledgment. With replication factor one only the leader may hold data. Producer retry protection cannot deduplicate a separate application send after a crash. Avoid claiming replicated durability on one broker.
3. Q135 — An envelope carries event identity, version and scope. The log consumer validates type and version before typed processing. Deploy tolerant readers or a versioned route before incompatible writers. Avoid assuming Java compilation checks stored messages.
4. Q139 — Pending intent survives the request. Retryable failures are rescheduled until the attempt limit. Exhausted rows require explicit recovery. Investigate before replay. Avoid promising unconditional eventual delivery.
5. Q141 — The adapter has a narrower topic allowlist than configuration. An incident-created topic fails before the send call with default names. No. Reconcile policy in code and test configured business topics. Avoid diagnosing every failure as lag.
6. Q147 — Repeatedly bad records can obstruct healthy traffic. The listener error handler distinguishes retry behavior and recovery. Inject an unsupported schema in an isolated topic and inspect destination, headers and committed offset. Avoid assuming a configured DLT proves routing.
7. Q155 — A namespace separates incompatible serialized shapes. Project identity and filter hashes distinguish views. Include actor scope for personalized output or exclude it from shared cache entries. Avoid assuming one project implies identical views.
8. Q161 — A Lua operation reads and updates a Redis hash atomically. One key holds tokens and last refill time with expiration. Two requests can spend the same observed balance without serialization. Avoid assuming a Java monitor spans machines.

Check E12 and E13 against [solutions](solutions.md).

## Round 4 · AI, RAG and system design

1. Q187 — A durable job decouples user response from provider latency. A worker can claim and record attempts separately. Inspect the completed attempt and validated analysis. Admission alone proves neither. Avoid showing a queued job as a diagnosis.
2. Q189 — Provider latency should not occupy a database connection. TransactionTemplate bounds the claim and attempt creation. An old result must pass ownership checks. Inspect affected rows and test a successor claim. Avoid assuming a timeout stops model billing.
3. Q191 — The builder gathers scoped incident facts and evidence. Deadlines limit extra trace and historical context. It establishes an observation. Test alternative explanations against independent evidence. Avoid equating co-occurrence with cause.
4. Q195 — ChatClient and model options wrap provider calls. The adapter sets a schema, completion budget and optional callbacks. Still parse, validate citations and assess semantics independently. Avoid trusting valid JSON.
5. Q199 — The exposed tools are scoped investigation callbacks. The session supplies project and incident scope and counts calls. Treat logs as data and enforce capability limits outside the prompt. No repair action follows from model text. Avoid relying only on instructions.
6. Q201 — The validator compares output with registered evidence and knowledge IDs. It also rejects empty, oversized and malformed responses. Yes. Existence is weaker than entailment. Review the cited text against the claim. Avoid describing validation as hallucination elimination.
7. Q207 — SQL can combine scoped metadata and vector distance in one database. Cosine distance orders embeddings while relational predicates constrain candidates. No matching HNSW index in the migrations. Benchmark exact scans before considering approximate recall trade-offs. Avoid claiming an approximate index by default.
8. Q211 — Compare retrieved document IDs against labeled expected evidence. Measure retrieval separately from the generated answer using fixed queries. They expose irrelevant context and let you test abstention. Follow with human citation review. Avoid using model confidence as ground truth.

Check E18 and E21 against [solutions](solutions.md).

## Round 5 · Complete project defense

1. Q075 — One construction path can enforce validation and normalization. Both ingestion shapes need the same domain representation. Every caller would need to supply already normalized fields or duplicate orchestration. Avoid calling every constructor a factory pattern.
2. Q127 — The service key is derived from project and service IDs. The producer sends it with the serialized envelope. More partitions alone cannot split one hot key. Sharding changes ordering requirements. Avoid promising uniform distribution.
3. Q143 — A conditional update checks current ownership. An old worker cannot mark a newly claimed row with its stale token. No. It protects database status only. A recipient may already have a copy. Avoid equating ownership with remote cancellation.
4. Q175 — One failure in one request is a noisy 100 percent. A minimum population precedes the percentage decision. 15 percent exceeds it provided the sample gate passes. Keep the denominator tied to eligible traffic. Avoid counting every log line as a request.
5. Q217 — Pressure signals can trigger earlier admission limits. Rejecting optional work preserves scarce resources. Use observed saturation and latency for each workload and test recovery below thresholds. Avoid inventing an SLO from defaults.
6. Q233 — The JDK builds the JAR and a JRE runs it. Runtime uses a dedicated user and copies a SNAPSHOT artifact. The packaging command skips tests. Require independent verification and review the artifact glob for version changes. Avoid claiming image creation is a test gate.
7. Q241 — Maven verify runs later lifecycle checks beyond compilation. Frontend testing and scanning are separate jobs. Here lint invokes TypeScript checking. Read package scripts before describing static checks. Avoid counting the same check twice.
8. Q255 — Real broker and database behavior matters to offset and receipt tests. The flow covers publication, duplicates and recovery paths under test configuration. Check the sent event types. Add explicit incident-created routing through the real producer. Avoid assuming one topic covers the allowlist.

Check E14 and E30 against [solutions](solutions.md).
