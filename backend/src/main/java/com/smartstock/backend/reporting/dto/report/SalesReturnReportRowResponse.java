package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.Instant;

public record SalesReturnReportRowResponse(
    Long returnId,
    String returnNumber,
    Long saleId,
    String invoiceNumber,
    Instant returnedAt,
    String reason,
    String processedByUsername,
    BigDecimal totalReturnedQuantity,
    BigDecimal restockedQuantity,
    BigDecimal nonRestockedQuantity,
    BigDecimal returnValueAmount,
    BigDecimal refundedAmount,
    BigDecimal unrefundedCredit
) {
}
