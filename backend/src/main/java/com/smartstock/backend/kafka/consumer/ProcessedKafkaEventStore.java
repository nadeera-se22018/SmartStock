package com.smartstock.backend.kafka.consumer;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ProcessedKafkaEventStore {
    private static final String INSERT_SQL =
        "INSERT INTO processed_kafka_events (event_id, topic, event_type, consumer_group, aggregate_id) "
            + "VALUES (?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    public ProcessedKafkaEventStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Atomically records an event_id as processed inside the caller's transaction.
     *
     * @return {@code true} if this event_id was newly claimed; {@code false} if it was already processed.
     */
    public boolean tryMarkProcessed(
        String eventId,
        String topic,
        String eventType,
        String consumerGroup,
        String aggregateId
    ) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(consumerGroup, "consumerGroup must not be null");
        try {
            int inserted = jdbcTemplate.update(
                INSERT_SQL,
                eventId,
                topic,
                eventType,
                consumerGroup,
                aggregateId
            );
            return inserted > 0;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }
}
