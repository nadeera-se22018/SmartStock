package com.smartstock.backend.reporting.dto.report;

import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;

public record InventoryStockReportResponse(
    ReportMetadataResponse metadata,
    InventoryStockSummaryResponse summary,
    PageResponse<InventoryStockRowResponse> page
) {
}
