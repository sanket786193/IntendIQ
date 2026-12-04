# Detection Correlation Policy

IncidentIQ groups qualifying failures strictly inside `(project_id, service_id, environment)` boundaries using `SERVICE`, `ERROR_FINGERPRINT`, or `TRACE_ID`. Events sharing a `correlationId` or timestamp proximity are never assumed to be causally linked across unrelated services; cross-service topology correlation is reserved for future phases.
