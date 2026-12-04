# ADR: Versioned Error Fingerprinting Strategy

## Status
Accepted (Phase 06)

## Decision
Hash normalized sanitized templates (`v1` SHA-256) preserving project, service, environment, exception type, logger name, and top stack frame while normalizing only volatile UUIDs, timestamps, IPs, hex tokens, and standalone numeric IDs (`<number>`). Version `fingerprint_version` in `detection_candidates` so historical episodes remain traceable across future template refinements.
