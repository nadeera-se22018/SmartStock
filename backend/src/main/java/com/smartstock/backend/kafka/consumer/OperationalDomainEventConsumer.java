package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.SmartStockTopics;
import com.smartstock.backend.kafka.event.GoodsReceivedEvent;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;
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
public class OperationalDomainEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(OperationalDomainEventConsumer.class);
    private static final TypeReference<DomainEventEnvelope<SaleCreatedEvent>> SALE_CREATED_TYPE =
        new TypeReference<>() { };
    private static final TypeReference<DomainEventEnvelope<GoodsReceivedEvent>> GOODS_RECEIVED_TYPE =
        new TypeReference<>() { };
    private static final TypeReference<DomainEventEnvelope<SalesReturnRefundedEvent>> RETURN_REFUNDED_TYPE =
        new TypeReference<>() { };

    private final ProcessedKafkaEventStore processedEventStore;
    private final OperationalEventHandler eventHandler;
    private final JsonMapper jsonMapper;
    private final String consumerGroup;

    public OperationalDomainEventConsumer(
        ProcessedKafkaEventStore processedEventStore,
        OperationalEventHandler eventHandler,
        JsonMapper jsonMapper,
        @Value("${spring.kafka.consumer.group-id:smartstock-backend}") String consumerGroup
    ) {
        this.processedEventStore = processedEventStore;
        this.eventHandler = eventHandler;
        this.jsonMapper = jsonMapper;
        this.consumerGroup = consumerGroup;
    }

    @Transactional
    @KafkaListener(
        topics = {
            SmartStockTopics.SALES_CREATED,
            SmartStockTopics.PURCHASING_GOODS_RECEIVED,
            SmartStockTopics.SALES_RETURN_REFUNDED
        },
        groupId = "${spring.kafka.consumer.group-id:smartstock-backend}"
    )
    public void consume(ConsumerRecord<String, String> record) {
        String topic = record.topic();
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("Kafka record topic must not be blank.");
        }
        switch (topic) {
            case SmartStockTopics.SALES_CREATED -> {
                DomainEventEnvelope<SaleCreatedEvent> envelope = deserialize(record.value(), SALE_CREATED_TYPE, topic);
                if (claimEvent(envelope, topic)) {
                    eventHandler.onSaleCreated(envelope);
                }
            }
            case SmartStockTopics.PURCHASING_GOODS_RECEIVED -> {
                DomainEventEnvelope<GoodsReceivedEvent> envelope =
                    deserialize(record.value(), GOODS_RECEIVED_TYPE, topic);
                if (claimEvent(envelope, topic)) {
                    eventHandler.onGoodsReceived(envelope);
                }
            }
            case SmartStockTopics.SALES_RETURN_REFUNDED -> {
                DomainEventEnvelope<SalesReturnRefundedEvent> envelope =
                    deserialize(record.value(), RETURN_REFUNDED_TYPE, topic);
                if (claimEvent(envelope, topic)) {
                    eventHandler.onSalesReturnRefunded(envelope);
                }
            }
            default -> throw new IllegalArgumentException("Unsupported operational Kafka topic: " + topic);
        }
    }

    private boolean claimEvent(DomainEventEnvelope<?> envelope, String topic) {
        if (envelope == null || envelope.eventId() == null || envelope.eventId().isBlank()) {
            throw new IllegalArgumentException("Kafka event envelope must contain a non-blank eventId.");
        }
        String eventId = envelope.eventId().trim();
        boolean claimed = processedEventStore.tryMarkProcessed(
            eventId, topic, envelope.eventType(), consumerGroup, envelope.aggregateId()
        );
        if (!claimed) {
            log.debug("Skipping duplicate operational event [eventId={} topic={}].", eventId, topic);
        }
        return claimed;
    }

    private <T> DomainEventEnvelope<T> deserialize(
        String payload,
        TypeReference<DomainEventEnvelope<T>> typeReference,
        String topic
    ) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("Kafka event payload for topic '" + topic + "' must not be blank.");
        }
        try {
            return jsonMapper.readValue(payload, typeReference);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Failed to deserialize event payload for topic '" + topic + "'.", exception);
        }
    }
}
