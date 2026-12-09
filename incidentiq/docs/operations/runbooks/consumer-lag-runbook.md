# Runbook: Kafka Consumer Lag Accumulation

## Detection Signals
- Growing difference between produced topic offsets and consumer group committed offsets.
- Delayed detection candidate evaluation or delayed notifications.

## Recovery Steps
1. Check consumer container health and slow downstream operations (DB pool latency or slow SMTP/HTTP endpoints — verify notification circuit breakers aren't stuck waiting on long timeouts).
2. Verify `spring.kafka.listener` concurrency matches partition count (`incidentiq.messaging.topics.partitions`).
3. Scale backend replicas horizontally up to topic partition count (`consumer-group-id: incidentiq-log-processing-v1`).
4. Check `incidentiq_kafka_consumer_retries_total` vs `incidentiq_kafka_consumer_processed_total`.
