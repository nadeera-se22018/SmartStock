package com.smartstock.backend.kafka.consumer;

import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.event.GoodsReceivedEvent;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.kafka.event.SalesReturnRefundedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingOperationalEventHandler implements OperationalEventHandler {
    private static final Logger log = LoggerFactory.getLogger(LoggingOperationalEventHandler.class);

    @Override
    public void onSaleCreated(DomainEventEnvelope<SaleCreatedEvent> envelope) {
        SaleCreatedEvent event = envelope.payload();
        log.info(
            "Processed sale created event [eventId={}]: saleId={} invoice={} total={} paymentStatus={}",
            envelope.eventId(),
            event.saleId(),
            event.invoiceNumber(),
            event.totalAmount(),
            event.paymentStatus()
        );
    }

    @Override
    public void onGoodsReceived(DomainEventEnvelope<GoodsReceivedEvent> envelope) {
        GoodsReceivedEvent event = envelope.payload();
        log.info(
            "Processed goods received event [eventId={}]: receiptId={} receiptNumber={} purchaseOrderId={} status={}",
            envelope.eventId(),
            event.goodsReceiptId(),
            event.receiptNumber(),
            event.purchaseOrderId(),
            event.purchaseStatusAfterReceipt()
        );
    }

    @Override
    public void onSalesReturnRefunded(DomainEventEnvelope<SalesReturnRefundedEvent> envelope) {
        SalesReturnRefundedEvent event = envelope.payload();
        log.info(
            "Processed sales return refunded event [eventId={}]: refundId={} refundNumber={} saleId={} amount={}",
            envelope.eventId(),
            event.refundId(),
            event.refundNumber(),
            event.saleId(),
            event.amount()
        );
    }
}
