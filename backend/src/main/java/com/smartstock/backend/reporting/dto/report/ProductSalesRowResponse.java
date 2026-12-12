package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;

public record ProductSalesRowResponse(
    Long productId,
    String sku,
    String productName,
    String categoryName,
    BigDecimal unitsSold,
    BigDecimal unitsReturned,
    BigDecimal netUnitsSold,
    BigDecimal grossRevenueExTax,
    BigDecimal taxAmount,
    BigDecimal grossSales,
    BigDecimal returnsCredited,
    BigDecimal netSales,
    BigDecimal estimatedCogs,
    BigDecimal grossProfitEstimate
) {
}
