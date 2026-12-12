package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;

import java.math.BigDecimal;
import java.util.List;

public record SalesSummaryReportResponse(
    ReportMetadataResponse metadata,
    TrendGranularity groupBy,
    long totalSalesCount,
    BigDecimal totalGrossSales,
    BigDecimal totalDiscount,
    BigDecimal totalTax,
    BigDecimal totalReturnsCredited,
    BigDecimal totalNetSales,
    BigDecimal totalAmountCollected,
    BigDecimal totalRefundsPaid,
    BigDecimal totalNetCollected,
    List<SalesSummaryRowResponse> rows
) {
}
