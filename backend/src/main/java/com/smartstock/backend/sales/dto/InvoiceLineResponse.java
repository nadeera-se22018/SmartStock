package com.smartstock.backend.sales.dto;

import java.math.BigDecimal;

public record InvoiceLineResponse(
    String productSku,
    String productName,
    BigDecimal quantity,
    BigDecimal unitPrice,
    BigDecimal discountRate,
    BigDecimal discountAmount,
    BigDecimal taxRate,
    BigDecimal taxAmount,
    BigDecimal lineTotal
) {
}