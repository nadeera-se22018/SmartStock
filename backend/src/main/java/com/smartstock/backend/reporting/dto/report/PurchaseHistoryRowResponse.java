package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PurchaseHistoryRowResponse(
    Long purchaseOrderId,
    String orderNumber,
    Long supplierId,
    String supplierName,
    String status,
    LocalDate orderDate,
    LocalDate expectedDate,
    long itemCount,
    BigDecimal totalOrderedQuantity,
    BigDecimal totalReceivedQuantity,
    BigDecimal subtotal,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    String createdByUsername
) {
}
