package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.reporting.dto.common.StockStatus;

import java.math.BigDecimal;

public record InventoryStockRowResponse(
    Long productId,
    String sku,
    String barcode,
    String productName,
    String categoryName,
    String unit,
    boolean active,
    BigDecimal quantityOnHand,
    BigDecimal quantityReserved,
    BigDecimal availableQuantity,
    BigDecimal reorderLevel,
    BigDecimal costPrice,
    BigDecimal sellingPrice,
    BigDecimal stockValuation,
    StockStatus stockStatus
) {
}
