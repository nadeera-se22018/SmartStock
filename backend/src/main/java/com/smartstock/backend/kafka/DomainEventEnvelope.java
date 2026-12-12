package com.smartstock.backend.kafka;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record DomainEventEnvelope<T>(
    String eventId,
    String eventType,
    String topic,
    String aggregateType,
    String aggregateId,
    Instant occurredAt,
    T payload
) {
    public DomainEventEnvelope {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(aggregateType, "aggregateType must not be null");
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }

    public static <T> DomainEventEnvelope<T> of(
        String eventType,
        String topic,
        String aggregateType,
        String aggregateId,
        T payload
    ) {
        return new DomainEventEnvelope<>(
            UUID.randomUUID().toString(),
            eventType,
            topic,
            aggregateType,
            aggregateId,
            Instant.now(),
            payload
        );
    }
}
