package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.event.InventoryLowStockEvent;

public interface LowStockAlertHandler {
    void handle(DomainEventEnvelope<InventoryLowStockEvent> envelope);
}
