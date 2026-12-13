package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.SmartStockTopics;
import com.smartstock.backend.kafka.event.GoodsReceivedEvent;
import com.smartstock.backend.kafka.event.InventoryLowStockEvent;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KafkaConsumersIdempotencyTest {

    @Mock
    private ProcessedKafkaEventStore processedEventStore;

    @Mock
    private LowStockAlertHandler lowStockAlertHandler;

    @Mock
    private OperationalEventHandler operationalEventHandler;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void lowStockConsumerProcessesNewEventAndSkipsDuplicateEventId() {
        LowStockAlertConsumer consumer = new LowStockAlertConsumer(
            processedEventStore, lowStockAlertHandler, jsonMapper, "smartstock-backend"
        );
        DomainEventEnvelope<InventoryLowStockEvent> envelope = new DomainEventEnvelope<>(
            "evt-low-1",
            "INVENTORY_LOW_STOCK",
            SmartStockTopics.INVENTORY_LOW_STOCK,
            "PRODUCT",
            "7",
            Instant.parse("2026-04-01T10:00:00Z"),
            new InventoryLowStockEvent(
                7L, "SKU-7", "Milk", new BigDecimal("4.0000"), BigDecimal.ZERO.setScale(4),
                new BigDecimal("4.0000"), new BigDecimal("5.0000"), false, "SALE", "SALE", 44L
            )
        );
        String json = jsonMapper.writeValueAsString(envelope);
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
            SmartStockTopics.INVENTORY_LOW_STOCK, 0, 10L, "7", json
        );

        when(processedEventStore.tryMarkProcessed(
            "evt-low-1", SmartStockTopics.INVENTORY_LOW_STOCK, "INVENTORY_LOW_STOCK", "smartstock-backend", "7"
        )).thenReturn(true, false);

        consumer.consume(record);
        consumer.consume(record);

        verify(lowStockAlertHandler, times(1)).handle(any());
    }

    @Test
    void lowStockConsumerRejectsMalformedPayloadAsIllegalArgument() {
        LowStockAlertConsumer consumer = new LowStockAlertConsumer(
            processedEventStore, lowStockAlertHandler, jsonMapper, "smartstock-backend"
        );
        ConsumerRecord<String, String> malformed = new ConsumerRecord<>(
            SmartStockTopics.INVENTORY_LOW_STOCK, 0, 11L, "7", "{not-valid-json"
        );

        assertThrows(IllegalArgumentException.class, () -> consumer.consume(malformed));
        verifyNoInteractions(processedEventStore, lowStockAlertHandler);
    }

    @Test
    void operationalConsumerHandlesAllOperationalTopicsAndSkipsDuplicates() {
        OperationalDomainEventConsumer consumer = new OperationalDomainEventConsumer(
            processedEventStore, operationalEventHandler, jsonMapper, "smartstock-backend"
        );

        DomainEventEnvelope<SaleCreatedEvent> saleEnvelope = new DomainEventEnvelope<>(
            "evt-sale-1",
            "SALE_CREATED",
            SmartStockTopics.SALES_CREATED,
            "SALE",
            "44",
            Instant.parse("2026-04-01T10:00:00Z"),
            new SaleCreatedEvent(
                44L, "INV-000044", null, 41L, new BigDecimal("50.0000"), new BigDecimal("50.0000"),
                "PAID", "USD", 2, Instant.parse("2026-04-01T10:00:00Z")
            )
        );
        DomainEventEnvelope<GoodsReceivedEvent> receiptEnvelope = new DomainEventEnvelope<>(
            "evt-gr-1",
            "GOODS_RECEIVED",
            SmartStockTopics.PURCHASING_GOODS_RECEIVED,
            "GOODS_RECEIPT",
            "30",
            Instant.parse("2026-04-01T11:00:00Z"),
            new GoodsReceivedEvent(
                30L, "GR-2026-1", 10L, "PO-2026-1", 1L, 7L, "RECEIVED",
                Instant.parse("2026-04-01T11:00:00Z"),
                List.of(new GoodsReceivedEvent.GoodsReceivedItemPayload(3L, new BigDecimal("5.0000")))
            )
        );
        DomainEventEnvelope<SalesReturnRefundedEvent> refundEnvelope = new DomainEventEnvelope<>(
            "evt-ref-1",
            "SALES_RETURN_REFUNDED",
            SmartStockTopics.SALES_RETURN_REFUNDED,
            "SALES_RETURN_REFUND",
            "101",
            Instant.parse("2026-04-01T12:00:00Z"),
            new SalesReturnRefundedEvent(
                101L, "RF-1", 91L, "RET-1", 44L, "INV-000044",
                new BigDecimal("20.0000"), "CASH", "REF-1", 41L
            )
        );

        ConsumerRecord<String, String> saleRecord = new ConsumerRecord<>(
            SmartStockTopics.SALES_CREATED, 0, 1L, "44", jsonMapper.writeValueAsString(saleEnvelope)
        );
        ConsumerRecord<String, String> receiptRecord = new ConsumerRecord<>(
            SmartStockTopics.PURCHASING_GOODS_RECEIVED, 0, 2L, "30", jsonMapper.writeValueAsString(receiptEnvelope)
        );
        ConsumerRecord<String, String> refundRecord = new ConsumerRecord<>(
            SmartStockTopics.SALES_RETURN_REFUNDED, 0, 3L, "101", jsonMapper.writeValueAsString(refundEnvelope)
        );

        when(processedEventStore.tryMarkProcessed(
            eq("evt-sale-1"), eq(SmartStockTopics.SALES_CREATED), eq("SALE_CREATED"), eq("smartstock-backend"), eq("44")
        )).thenReturn(true, false);
        when(processedEventStore.tryMarkProcessed(
            eq("evt-gr-1"), eq(SmartStockTopics.PURCHASING_GOODS_RECEIVED), eq("GOODS_RECEIVED"),
            eq("smartstock-backend"), eq("30")
        )).thenReturn(true, false);
        when(processedEventStore.tryMarkProcessed(
            eq("evt-ref-1"), eq(SmartStockTopics.SALES_RETURN_REFUNDED), eq("SALES_RETURN_REFUNDED"),
            eq("smartstock-backend"), eq("101")
        )).thenReturn(true, false);

        consumer.consume(saleRecord);
        consumer.consume(saleRecord);
        consumer.consume(receiptRecord);
        consumer.consume(receiptRecord);
        consumer.consume(refundRecord);
        consumer.consume(refundRecord);

        verify(operationalEventHandler, times(1)).onSaleCreated(any());
        verify(operationalEventHandler, times(1)).onGoodsReceived(any());
        verify(operationalEventHandler, times(1)).onSalesReturnRefunded(any());
    }
}
