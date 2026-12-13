package com.smartstock.backend.reporting.service;

import com.smartstock.backend.reporting.dto.common.TrendGranularity;
import com.smartstock.backend.reporting.dto.dashboard.AiInsightsResponse;
import com.smartstock.backend.reporting.dto.dashboard.DashboardResponse;
import com.smartstock.backend.reporting.dto.dashboard.SalesTrendResponse;

import java.time.LocalDate;

public interface DashboardService {
    DashboardResponse getDashboard(LocalDate from, LocalDate to, String timezone, Integer recentLimit);

    SalesTrendResponse getSalesTrends(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone);

    AiInsightsResponse getAiInsights(LocalDate from, LocalDate to, String timezone, Integer forecastDays);
}
