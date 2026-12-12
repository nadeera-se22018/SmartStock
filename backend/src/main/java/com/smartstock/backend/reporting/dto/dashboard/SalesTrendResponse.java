package com.smartstock.backend.reporting.dto.dashboard;

import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;
import com.smartstock.backend.reporting.dto.common.TrendGranularity;

import java.util.List;

public record SalesTrendResponse(
    ReportMetadataResponse metadata,
    TrendGranularity groupBy,
    List<SalesTrendPointResponse> points
) {
}
