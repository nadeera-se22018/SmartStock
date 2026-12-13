package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.event.InventoryLowStockEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingLowStockAlertHandler implements LowStockAlertHandler {
    private static final Logger log = LoggerFactory.getLogger(LoggingLowStockAlertHandler.class);

    @Override
    public void handle(DomainEventEnvelope<InventoryLowStockEvent> envelope) {
        InventoryLowStockEvent event = envelope.payload();
        log.warn(
            "Low-stock alert received [eventId={}]: productId={} sku={} name='{}' onHand={} available={} reorderLevel={} outOfStock={} trigger={}",
            envelope.eventId(),
            event.productId(),
            event.sku(),
            event.productName(),
            event.quantityOnHand(),
            event.availableQuantity(),
            event.reorderLevel(),
            event.outOfStock(),
            event.triggerMovementType()
        );
    }
}
