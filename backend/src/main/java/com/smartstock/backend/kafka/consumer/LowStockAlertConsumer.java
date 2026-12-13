package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.SmartStockTopics;
import com.smartstock.backend.kafka.event.InventoryLowStockEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LowStockAlertConsumer {
    private static final Logger log = LoggerFactory.getLogger(LowStockAlertConsumer.class);
    private static final TypeReference<DomainEventEnvelope<InventoryLowStockEvent>> LOW_STOCK_TYPE =
        new TypeReference<>() { };

    private final ProcessedKafkaEventStore processedEventStore;
    private final LowStockAlertHandler alertHandler;
    private final JsonMapper jsonMapper;
    private final String consumerGroup;

    public LowStockAlertConsumer(
        ProcessedKafkaEventStore processedEventStore,
        LowStockAlertHandler alertHandler,
        JsonMapper jsonMapper,
        @Value("${spring.kafka.consumer.group-id:smartstock-backend}") String consumerGroup
    ) {
        this.processedEventStore = processedEventStore;
        this.alertHandler = alertHandler;
        this.jsonMapper = jsonMapper;
        this.consumerGroup = consumerGroup;
    }

    @Transactional
    @KafkaListener(
        topics = SmartStockTopics.INVENTORY_LOW_STOCK,
        groupId = "${spring.kafka.consumer.group-id:smartstock-backend}"
    )
    public void consume(ConsumerRecord<String, String> record) {
        DomainEventEnvelope<InventoryLowStockEvent> envelope = deserialize(record.value());
        String eventId = requireEventId(envelope);
        String topic = record.topic() != null ? record.topic() : SmartStockTopics.INVENTORY_LOW_STOCK;
        if (!processedEventStore.tryMarkProcessed(
            eventId, topic, envelope.eventType(), consumerGroup, envelope.aggregateId()
        )) {
            log.debug("Skipping duplicate low-stock event [eventId={} topic={}].", eventId, topic);
            return;
        }
        alertHandler.handle(envelope);
    }

    private DomainEventEnvelope<InventoryLowStockEvent> deserialize(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("Kafka low-stock event payload must not be blank.");
        }
        try {
            return jsonMapper.readValue(payload, LOW_STOCK_TYPE);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Failed to deserialize low-stock event payload.", exception);
        }
    }

    private String requireEventId(DomainEventEnvelope<?> envelope) {
        if (envelope == null || envelope.eventId() == null || envelope.eventId().isBlank()) {
            throw new IllegalArgumentException("Kafka event envelope must contain a non-blank eventId.");
        }
        return envelope.eventId().trim();
    }
}
