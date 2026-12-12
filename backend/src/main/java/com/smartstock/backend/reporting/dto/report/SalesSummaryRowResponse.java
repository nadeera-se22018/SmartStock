package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalesSummaryRowResponse(
    String periodKey,
    LocalDate periodStart,
    LocalDate periodEnd,
    long salesCount,
    BigDecimal grossSales,
    BigDecimal discountTotal,
    BigDecimal taxTotal,
    BigDecimal returnsCredited,
    BigDecimal netSales,
    BigDecimal amountCollected,
    BigDecimal refundsPaid,
    BigDecimal netCollected
) {
}
