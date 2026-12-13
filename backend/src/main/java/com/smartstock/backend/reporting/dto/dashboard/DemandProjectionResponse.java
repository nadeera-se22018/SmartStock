package com.smartstock.backend.reporting.dto.dashboard;

import java.math.BigDecimal;

public record DemandProjectionResponse(
    BigDecimal projectedRevenue,
    long projectedSalesCount,
    BigDecimal averageDailyRevenue,
    BigDecimal trendChangePercent,
    String trendDirection,
    String confidenceLevel,
    int activeSalesDays,
    int observedDays
) {
}
