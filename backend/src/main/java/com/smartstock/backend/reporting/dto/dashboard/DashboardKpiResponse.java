package com.smartstock.backend.reporting.dto.dashboard;

import java.math.BigDecimal;

public record DashboardKpiResponse(
    BigDecimal totalGrossSales,
    BigDecimal totalReturnsCredited,
    BigDecimal totalNetSales,
    long completedSalesCount,
    BigDecimal grossProfitEstimate,
    BigDecimal inventoryValuation,
    long lowStockCount,
    long outOfStockCount,
    long outstandingPurchaseOrdersCount,
    BigDecimal outstandingPurchaseOrdersValue
) {
}
