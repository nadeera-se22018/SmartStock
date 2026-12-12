package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.reporting.dto.common.StockStatus;

import java.math.BigDecimal;

public record LowStockProductRowResponse(
    Long productId,
    String sku,
    String productName,
    String categoryName,
    BigDecimal quantityOnHand,
    BigDecimal availableQuantity,
    BigDecimal reorderLevel,
    BigDecimal shortfallQuantity,
    StockStatus stockStatus,
    BigDecimal costPrice,
    BigDecimal estimatedReorderCost
) {
}
