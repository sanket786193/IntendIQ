package com.incidentiq.messaging.application.port.out;

import com.incidentiq.messaging.domain.model.ConsumerReceipt;
import java.time.Instant;
import java.util.UUID;

public interface ConsumerReceiptRepositoryPort {

    boolean recordReceiptIfAbsent(ConsumerReceipt receipt);

    boolean existsByConsumerAndEventId(String consumerName, UUID eventId);

    int deleteOlderThanBatch(Instant cutoff, int batchSize);
}
