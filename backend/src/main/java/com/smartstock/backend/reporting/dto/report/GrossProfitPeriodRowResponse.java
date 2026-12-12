package com.smartstock.backend.reporting.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GrossProfitPeriodRowResponse(
    String periodKey,
    LocalDate periodStart,
    LocalDate periodEnd,
    BigDecimal grossRevenueExTax,
    BigDecimal returnedRevenueExTax,
    BigDecimal netRevenueExTax,
    BigDecimal grossCogs,
    BigDecimal restockedCogs,
    BigDecimal netCogs,
    BigDecimal grossProfitEstimate,
    BigDecimal grossMarginPercent
) {
}
