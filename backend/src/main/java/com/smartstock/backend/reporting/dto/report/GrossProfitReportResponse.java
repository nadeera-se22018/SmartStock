package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;

import java.math.BigDecimal;
import java.util.List;

public record GrossProfitReportResponse(
    ReportMetadataResponse metadata,
    TrendGranularity groupBy,
    Long categoryId,
    BigDecimal grossRevenueExTax,
    BigDecimal returnedRevenueExTax,
    BigDecimal netRevenueExTax,
    BigDecimal grossCogs,
    BigDecimal restockedCogs,
    BigDecimal netCogs,
    BigDecimal grossProfitEstimate,
    BigDecimal grossMarginPercent,
    List<GrossProfitPeriodRowResponse> periods
) {
}
