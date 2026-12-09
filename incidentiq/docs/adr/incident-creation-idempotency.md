# ADR: Multi-Layer Incident Creation Idempotency

## Context
Kafka delivers at-least-once and manual UI/API clients may retry network timeouts.

## Decision
Separate consumer receipt deduplication (`consumer_receipts` on `(consumer_name, event_id)`), business episode deduplication (`uq_incidents_primary_episode` + `uq_incident_detection_links_episode`), and manual request retry idempotency (`uq_incidents_manual_idempotency`).

## Consequences
Duplicate Kafka messages and concurrent duplicate episode deliveries cannot create duplicate incidents, and manual retries return the existing resource safely.
