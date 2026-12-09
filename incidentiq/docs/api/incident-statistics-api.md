# Incident Response Statistics API Reference

## Endpoint

`GET /api/v1/projects/{projectId}/incidents/statistics?from=<utc-iso>&to=<utc-iso>` (`VIEW_INCIDENTS`)

## Metric Definitions

- **MTTD (`meanTimeToDetectSeconds`)**: `AVG(created_at - first_observed_at)` over non-merged `AUTOMATIC` incidents with valid non-negative duration. Note: `first_observed_at` reflects the detection window start or supplied observation start, not an assumed absolute infrastructure failure origin.
- **MTTA (`meanTimeToAcknowledgeSeconds`)**: `AVG(acknowledged_at - opened_at)` over non-merged `incident_response_cycles`.
- **MTTR (`meanTimeToResolveSeconds`)**: `AVG(resolved_at - opened_at)` (**Mean Time to Resolve**, not Recover/Repair) over resolved non-merged response cycles.
- **Average Mitigation Time (`meanTimeToMitigateSeconds`)**: `AVG(mitigated_at - opened_at)` over mitigated non-merged response cycles.
- **Null-when-empty rule**: Averages return `null` (never `0.0`) when the corresponding `*SampleCount` is `0`.
- **Merged Incident Exclusion**: Incidents in `MERGED` status are counted under `totalIncidents` and `mergedIncidents`, and excluded from active operational counts and MTTD/MTTA/MTTR averages so duplicate merges do not skew metrics.
