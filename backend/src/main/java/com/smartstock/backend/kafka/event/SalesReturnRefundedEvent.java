package com.smartstock.backend.kafka.event;

import java.math.BigDecimal;

public record SalesReturnRefundedEvent(
    Long refundId,
    String refundNumber,
    Long salesReturnId,
    String returnNumber,
    Long saleId,
    String invoiceNumber,
    BigDecimal amount,
    String paymentMethod,
    String referenceNumber,
    Long processedByUserId
) {
}
