# 11 algorithms and dsa

[Contents](README.md) · [12 incident detection](12-incident-detection.md) →

Here n means input items, k distinct keys, d dimensions, and b total bytes. Time estimates describe local work or a specified plan. They exclude network, lock waits and physical I/O.

### Which endpoint is excluded?

[SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java) · The predicate is start exclusive and end inclusive. A 60-second window ending at 100 accepts 41 and 100 but excludes 40.

**Try it** — Why maintain a time tree? Write a counterexample before reading the answer key.

### How are similar errors grouped?

[ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java) · Normalize unstable message fragments before hashing a scoped canonical string. Request numbers can differ while exception and frame stay equal.

**Try it** — What if normalization removes meaningful codes? Write a counterexample before reading the answer key.

### Why gate on sample size?

[ErrorRateStrategy](../../src/main/java/com/incidentiq/detection/domain/strategy/ErrorRateStrategy.java) · One failure in one request is a noisy 100 percent. A minimum population precedes the percentage decision.

**Try it** — How do 3 failures in 20 compare to 10 percent? Write a counterexample before reading the answer key.

### How does jitter reduce retry waves?

[BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java) · A bounded factor spreads exponential delays. The exponent is capped and the final delay is clamped.

**Try it** — What is attempt three at 100 ms base and midpoint jitter? Write a counterexample before reading the answer key.

### Why combine ranks rather than scores?

[ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java) · Ranks avoid directly adding incomparable text and vector scores. Chunk contributions accumulate across both ranked lists.

**Try it** — What resolves equal fused scores? Write a counterexample before reading the answer key.

### Why overlap chunks?

[HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java) · Boundary text can carry the context needed by the next passage. The target uses a character estimate and overlap is bounded.

**Try it** — What if overlap equals chunk length? Write a counterexample before reading the answer key.

### How do you avoid one long manual dominating results?

[ContextReranker](../../src/main/java/com/incidentiq/rag/application/ranking/ContextReranker.java) · Per-document caps diversify the sorted candidates. Scope hints and verification state adjust scores before selection.

**Try it** — What happens to a stale result scored 1? Write a counterexample before reading the answer key.

### What must survive a cursor round trip?

[LogCursorCodec](../../src/main/java/com/incidentiq/ingestion/application/pipeline/LogCursorCodec.java) · The event time and identifier. URL-safe encoding makes the tuple transportable.

**Try it** — Is a decodable cursor trusted? Write a counterexample before reading the answer key.

## Work through these examples
### [SlidingWindowAggregator](../../src/main/java/com/incidentiq/detection/domain/algorithm/SlidingWindowAggregator.java)

Insert 8,6,9 then expire through 6. Time buckets retain 8,9. Dedup keys prevent a second insert. O(log k) tree lookup plus range and eviction work, O(n) memory. Deque if arrivals are sorted. How do you evict a duplicate key?

### [ErrorFingerprintGenerator](../../src/main/java/com/incidentiq/detection/domain/algorithm/ErrorFingerprintGenerator.java)

Two messages differing only by a normalized number share a template. Include project, service, environment, frame and version before SHA-256. Linear hash time and O(b) canonical text, regex cost depends on matches. Exact text splits noisy groups. Find a false merge.

### [RedisTokenBucketRateLimiter](../../src/main/java/com/incidentiq/reliability/infrastructure/ratelimit/RedisTokenBucketRateLimiter.java)

Capacity 5, balance 1, refill 2/s, wait 1s, cost 2 leaves 1. Refill, cap, decide, expire. O(1) per key operation, O(k) active buckets. Fixed windows permit boundary bursts. Compute retry time for cost 4.

### [BackoffCalculator](../../src/main/java/com/incidentiq/messaging/domain/service/BackoffCalculator.java)

100 ms base gives 100,200,400 at midpoint. Clamp exponent to 20 and jitter to a factor from 0.85 to 1.15 before final clamp. O(1) time and space. Linear delays recover faster but amplify long outages. Test cap saturation.

### [JdbcConsumerReceiptRepositoryAdapter](../../src/main/java/com/incidentiq/messaging/infrastructure/persistence/adapter/JdbcConsumerReceiptRepositoryAdapter.java)

Group G sees E twice and H sees E once. Two distinct group/event pairs can commit. Typical unique B-tree O(log n) probe and O(n) retained rows. A HashSet loses state on restart. Design replay retention.

### [JdbcLogEventRepositoryAdapter](../../src/main/java/com/incidentiq/ingestion/infrastructure/persistence/adapter/JdbcLogEventRepositoryAdapter.java)

Accumulate rows for A,B,A. Test duplicate and conflicting fingerprints separately before counting emitted rows. O(b) construction and storage plus database constraint work. Row-at-a-time reduces statement size but adds round trips. Bound a chunk.

### [LogCursorCodec](../../src/main/java/com/incidentiq/ingestion/application/pipeline/LogCursorCodec.java)

Two rows share time T. Encode T plus last ID and continue on the correct side of that tuple. O(b) codec. Matching B-tree seek plus p rows can approach O(log n + p), O(p) result. Offset pagination scans skipped rows. Test equal timestamps.

### [JdbcKnowledgeRepositoryAdapter](../../src/main/java/com/incidentiq/rag/infrastructure/persistence/adapter/JdbcKnowledgeRepositoryAdapter.java)

For unit vectors (1,0) and (0,1), dot is zero. Divide by norms for cosine and subtract distance from one. Exact scan O(nd) distance work, O(d) query plus top results. Approximate HNSW trades recall for speed. Reject incompatible dimensions and test zero norms.

### [ReciprocalRankFusion](../../src/main/java/com/incidentiq/rag/application/ranking/ReciprocalRankFusion.java)

With k=10 and lists A,B and B,C, B scores 1/12 + 1/11 above A at 1/11. O(n + kDistinct log kDistinct) expected with O(kDistinct) accumulators. Weighted scores require calibration. Design a tie.

### [HeadingAwareChunker](../../src/main/java/com/incidentiq/rag/application/chunking/HeadingAwareChunker.java)

A long section becomes bounded units with overlapping tails. A 200-character target caps overlap at 100. Work and storage scale with emitted text plus parsing. Heavy overlap duplicates data. Fixed slices lose heading context. Preserve a page marker.

### [TokenBudgetManager](../../src/main/java/com/incidentiq/analysis/application/context/TokenBudgetManager.java)

Trim timeline above five, notes above three, groups above three then evidence above five until budget or floors. Repeated section rescans can be O(n²), copies O(n) references. Maintain a running cost. Test oversized minimum context.

### [ContextReranker](../../src/main/java/com/incidentiq/rag/application/ranking/ContextReranker.java)

A verified item with service match at 1 becomes 1.265 before other adjustments. Sort and enforce document caps. O(n log n) comparison work plus text matches, O(n) storage. Learned ranking requires labels. Can a cap lower recall?
