package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.event.GoodsReceivedEvent;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;

public interface OperationalEventHandler {
    void onSaleCreated(DomainEventEnvelope<SaleCreatedEvent> envelope);

    void onGoodsReceived(DomainEventEnvelope<GoodsReceivedEvent> envelope);

    void onSalesReturnRefunded(DomainEventEnvelope<SalesReturnRefundedEvent> envelope);
}
