package com.smartstock.backend.reporting.dto.dashboard;

import com.smartstock.backend.reporting.dto.common.ReportMetadataResponse;

import java.util.List;

public record DashboardResponse(
    ReportMetadataResponse metadata,
    DashboardKpiResponse kpis,
    List<RecentTransactionResponse> recentTransactions
) {
}
