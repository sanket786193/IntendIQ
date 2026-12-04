# Detection Rule Engine & Strategy Pattern

## 1. Supported Rule Types

| `RuleType` | Evaluation Criterion | Minimum Sample / Guard |
|---|---|---|
| `ERROR_COUNT` | `matchingCount >= thresholdConfig.countThreshold` | Matching logs filtered by `levels`, `exceptionTypes`, `messageContains` literal substrings |
| `ERROR_RATE` | `(failedRequests * 100.0 / totalRequests) >= percentageThreshold` | Requires `eventCategory=HTTP_REQUEST_COMPLETED`, valid `httpStatus`, `totalSamples >= minimumSamples`, safe zero denominator |
| `LATENCY_THRESHOLD` | `latencyViolationCount >= minimumViolations` where `durationMs >= latencyThresholdMs` | Requires `eventCategory=HTTP_REQUEST_COMPLETED`, `durationMs >= 0` |
| `CRITICAL_EVENT` | `matchingCount >= 1` (`FATAL` / configured `criticalExceptions`) | Single qualifying event triggers immediately; normal `ERROR` logs ignored unless configured |

## 2. Strategy Registry & Security Guards

- [DetectionStrategyRegistry.java](file:///C:/Second-Project/incidentiq/incidentiq/src/main/java/com/incidentiq/detection/application/registry/DetectionStrategyRegistry.java) maps each `RuleType` unambiguously to its strategy and fails fast on duplicate registrations.
- Rules disallow executable scripts, SpEL expressions, SQL predicates, and user regexes inside conditions.
- Rule edits increment `revision` cleanly so historical candidates retain the exact `rule_revision` and `threshold_snapshot` that triggered them.
