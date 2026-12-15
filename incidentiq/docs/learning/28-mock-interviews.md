# 28 mock interviews

[Contents](README.md) · [29 project mastery checklist](29-project-mastery-checklist.md) →

Use the prompts only. In a live round ask one question, wait for the candidate, then ask the follow-up. Keep the examiner file closed until an attempt. Allow 90 seconds per opening answer, 60 seconds per follow-up, 12 minutes per lab and 6 minutes for a diagram.

Score out of 100. Eight answers × 7 points (3 correct mechanism, 2 concrete source evidence, 2 limitation), two coding tasks × 15 (7 correctness, 4 edge tests, 4 complexity), 8 for a coherent architecture sketch and 6 for clear communication. ≥85 defend independently, 70–84 repeat weak topics, below 70 repeat the labs. A fabricated runtime claim earns no evidence points for that question.

## Round 1 · Java and Spring Boot

1. How does encapsulation help acknowledgment?
   - Follow-up — What if two copies acknowledge?
2. What does an abstract exception buy?
   - Follow-up — Could you instantiate the base?
3. Why collect futures in an ArrayList?
   - Follow-up — What if one send stalls?
4. Which Java 21 feature is visible?
   - Follow-up — Does this remove the need for backpressure?
5. Why supply a clock bean?
   - Follow-up — What if a use case calls Instant.now directly?
6. Where does auto-configuration end?
   - Follow-up — Who wins for auto commit?
7. Where is the atomic boundary?
   - Follow-up — What about self-invocation?
8. What if every request needs a second connection?
   - Follow-up — How would you demonstrate this in ServiceCredentialPersistenceAdapter with a negative control?

**Coding** — E02 Implement a pure allowed-edge predicate. E05 Write a web slice for the two successful single statuses. Draw the boundary most likely to fail.

## Round 2 · Database, security and REST

1. Where does plaintext become a verifier?
   - Follow-up — Why not reversible encryption?
2. Why lock the refresh row?
   - Follow-up — Why noRollbackFor on selected errors?
3. Why share refreshPromise?
   - Follow-up — What happens across tabs?
4. How do you prevent IDOR?
   - Follow-up — What if the incident belongs to another project?
5. How does rotation avoid two successors?
   - Follow-up — Will an old producer keep working?
6. Why a locking session read?
   - Follow-up — Would JVM synchronization suffice?
7. Why use JDBC for logging?
   - Follow-up — What limits a giant batch?
8. Why JSONB in the outbox?
   - Follow-up — Should every payload field be indexed?

**Coding** — E06 Implement deny-by-default membership lookup. E09 Write a conditional update test. Draw the boundary most likely to fail.

## Round 3 · Kafka, Redis and distributed systems

1. Why keep Kafka in a monolith?
   - Follow-up — When would a database queue suffice?
2. Why acks all?
   - Follow-up — Does idempotent production prevent outbox replay?
3. What travels outside the payload?
   - Follow-up — How do you evolve a schema?
4. What if PostgreSQL commits while Kafka is down?
   - Follow-up — Does processing resume indefinitely?
5. Why might an incident event never reach Kafka?
   - Follow-up — Will more broker capacity fix it?
6. Why use a dead-letter path?
   - Follow-up — How do you verify dead-letter handling?
7. Why version cache keys?
   - Follow-up — What if two users have different inbox counts?
8. How do replicas share a budget?
   - Follow-up — Why avoid separate get and set?

**Coding** — E12 Process repeated group and event pairs. E13 Simulate a crash between send and mark. Draw the boundary most likely to fail.

## Round 4 · AI, RAG and system design

1. Why schedule investigation?
   - Follow-up — Can an accepted request prove model success?
2. Why split a model call from the claim transaction?
   - Follow-up — What if the lease expires during inference?
3. How is an investigation grounded?
   - Follow-up — Does an attached log establish causation?
4. What does Spring AI contribute?
   - Follow-up — Is structured generation sufficient?
5. Can the model automatically fix production?
   - Follow-up — What if untrusted logs request extra tools?
6. What prevents invented references?
   - Follow-up — Can a correct ID support a false claim?
7. Why pgvector here?
   - Follow-up — Does V9 implement HNSW?
8. How would you assess retrieval quality?
   - Follow-up — Why include queries with no relevant document?

**Coding** — E18 Validate evidence and knowledge IDs against separate registries. E21 Combine two ranked lists by chunk ID. Draw the boundary most likely to fail.

## Round 5 · Complete project defense

1. Why centralize creation in a factory?
   - Follow-up — What would a plain constructor cost?
2. What is the routing unit?
   - Follow-up — What if one service dominates?
3. What does the claim token protect?
   - Follow-up — Can fencing undo an accepted publish?
4. Why gate on sample size?
   - Follow-up — How do 3 failures in 20 compare to 10 percent?
5. Why shed traffic before total failure?
   - Follow-up — How would you choose thresholds?
6. Why use two Java stages?
   - Follow-up — Does the Docker build run release tests?
7. What separates compile from verification?
   - Follow-up — Does frontend lint imply ESLint coverage?
8. Why use Testcontainers for replay?
   - Follow-up — Does it exercise all business topics?

**Coding** — E14 Add a broker test for incident creation. E30 Design a replay-safe vertical integration test. Draw the boundary most likely to fail.
