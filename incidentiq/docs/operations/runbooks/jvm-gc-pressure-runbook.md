# Runbook: JVM Heap & GC Pause Pressure

## Detection Signals
- Alert: `IncidentIqJvmHeapHigh` (>85% heap)
- Elevated `rate(jvm_gc_pause_seconds_sum[1m])` or `BackpressureLevel` entering `ELEVATED` / `CRITICAL` (>=80% / >=92%).

## Mitigation Steps
1. Verify backpressure is shedding heavy non-critical routes (`AI_INVESTIGATION`, `RULE_SIMULATION`, `KNOWLEDGE_UPLOAD`).
2. Check for runaway large knowledge document uploads or unpaginated query responses.
3. Capture diagnostic thread dump / JFR profile cleanly (never commit heap dumps containing secrets).
4. Adjust JVM `-Xmx` / G1GC `-XX:MaxGCPauseMillis=200` and container memory limits proportionally.
