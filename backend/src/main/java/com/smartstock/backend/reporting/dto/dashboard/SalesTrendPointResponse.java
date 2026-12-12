package com.smartstock.backend.reporting.dto.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalesTrendPointResponse(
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
