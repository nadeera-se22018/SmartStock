package com.smartstock.backend.kafka.event;

import java.math.BigDecimal;
import java.time.Instant;

public record SaleCreatedEvent(
    Long saleId,
    String invoiceNumber,
    Long customerId,
    Long cashierId,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    String paymentStatus,
    String currencyCode,
    int itemCount,
    Instant occurredAt
) {
}
