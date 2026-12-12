package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SupplierTransactionRowResponse(
    Long supplierId,
    String supplierName,
    boolean active,
    long totalOrderCount,
    long outstandingOrderCount,
    long receivedOrderCount,
    long cancelledOrderCount,
    BigDecimal totalOrderedAmount,
    BigDecimal outstandingAmount,
    long goodsReceiptCount,
    LocalDate lastOrderDate
) {
}
