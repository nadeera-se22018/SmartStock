package com.smartstock.backend.sales.dto;

import java.math.BigDecimal;

public record SaleItemResponse(
    Long id,
    Long productId,
    String productSku,
    String productName,
    BigDecimal quantity,
    BigDecimal unitPrice,
    BigDecimal costPrice,
    BigDecimal discountRate,
    BigDecimal discountAmount,
    BigDecimal taxRate,
    BigDecimal taxAmount,
    BigDecimal lineSubtotal,
    BigDecimal lineTotal
) {
}